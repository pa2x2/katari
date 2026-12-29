package app.katari.webview.engine.page

import app.katari.core.common.web.ExtensionPageListener
import app.katari.core.common.web.ExtensionPageScript
import app.katari.webview.engine.devtools.DevToolsSession
import app.katari.webview.engine.devtools.PageTargets
import app.katari.webview.engine.devtools.evaluate
import app.katari.webview.engine.page.PageScripts.Companion.WORLD
import app.katari.webview.engine.page.ScriptConsole.Companion.POST
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.seconds

/**
 * The messages between an extension and the scripts of its page's documents ([ExtensionPageListener]). A script at the
 * start of every document puts a listener's object on `window`, whose messages reach the app through the console
 * ([ScriptConsole]).
 *
 * An isolated world is sent messages and scripts back: it is found by asking the world of that name in each of the
 * page's frames, those of other sites among them, for the document it belongs to. None of that needs the Runtime
 * domain enabled, which pages can tell.
 */
class PageMessages {
    private val listeners = CopyOnWriteArrayList<Listening>()

    // Only on the page's thread, those a reply went to
    private val answered = HashMap<Sender, Answered>()

    suspend fun listen(listener: ExtensionPageListener, scripts: PageScripts) {
        val listening = Listening(listener)
        listeners += listening
        scripts.add(ExtensionPageScript(listening.script(), listener.origins, listener.world))
    }

    /**
     * Hands [onMessage] the message a listener's object sent with the console [message]; false where it is one of the
     * page's own console messages.
     */
    fun read(message: String, onMessage: (PostedMessage) -> Unit): Boolean {
        val posted = listeners.firstNotNullOfOrNull { it.read(message) } ?: return false
        onMessage(posted)
        return true
    }

    /**
     * Where [sender] runs its scripts; null once its frame shows another document. A frame whose renderer is busy is
     * waited for, and none waits for another. What is sent as this returns arrives in the order of the calls.
     */
    suspend fun find(sender: Sender, targets: PageTargets): Context? {
        // Documents come and go, so a found one is kept only until another is answered
        if (sender !in answered) answered.values.removeIf { it.replies == 0 }
        val frame = answered.getOrPut(sender, ::Answered)
        frame.replies++
        return try {
            frame.finding.withLock { if (frame.isGone) null else frame.locate(sender, targets) }
        } finally {
            frame.replies--
            if (frame.isGone && frame.replies == 0) answered -= sender
        }
    }

    private suspend fun Answered.locate(sender: Sender, targets: PageTargets): Context? {
        // A renderer that ended answers nothing
        context = withTimeoutOrNull(FIND_TIMEOUT) {
            context?.takeIf { it.isOf(sender) } ?: search(sender, targets)
        }
        isGone = context == null
        return context
    }

    private suspend fun search(sender: Sender, targets: PageTargets): Context? = channelFlow {
        targets.frameSessions.forEach { session ->
            launch { session.search(sender)?.let { send(it) } }
        }
    }.firstOrNull()

    private suspend fun DevToolsSession.search(sender: Sender): Context? {
        val tree = call("Page.getFrameTree")?.get("frameTree")?.jsonObject ?: return null
        return tree.frameIds().firstNotNullOfOrNull { frame ->
            // The world the frame already has by that name
            val world = call(
                "Page.createIsolatedWorld",
                buildJsonObject {
                    put("frameId", frame)
                    put("worldName", sender.world)
                },
            )
            world?.get("executionContextId")?.jsonPrimitive?.int
                ?.let { Context(this, it) }
                ?.takeIf { it.isOf(sender) }
        }
    }

    private suspend fun Context.isOf(sender: Sender): Boolean =
        evaluate("globalThis.$WORLD?.document") == JsonPrimitive(sender.document).toString()

    private fun JsonObject.frameIds(): List<String> = buildList {
        this@frameIds["frame"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull?.let(::add)
        this@frameIds["childFrames"]?.jsonArray?.forEach { addAll(it.jsonObject.frameIds()) }
    }

    /**
     * A listener and the secret of its object, which only the documents it listens to know: none of another site can
     * post to it, and what a message says of where it is from was written before the page's scripts ran.
     */
    private class Listening(private val listener: ExtensionPageListener) {
        private val console = ScriptConsole()

        fun read(message: String): PostedMessage? {
            val posted = console.read(message) ?: return null
            val (isMainFrame, origin, document, text) = posted.split('\n', limit = 4)
            return PostedMessage(
                listener = listener,
                text = text,
                origin = origin,
                isFromMainFrame = isMainFrame.toBoolean(),
                sender = listener.world?.let { Sender(it, document) },
            )
        }

        fun script(): String {
            val name = JsonPrimitive(listener.name)
            val receiver = """
                object.onmessage = null;
                $WORLD.receivers[$name] = (data) => {
                    const event = new MessageEvent('message', { data });
                    object.onmessage?.(event);
                    object.dispatchEvent(event);
                };
            """.trimIndent()
            val isInWorld = listener.world != null
            return """
                {
                    ${console.script}
                    const from = (window === top) + '\n' + origin + '\n' + ${if (isInWorld) "$WORLD.document" else "''"} + '\n';
                    const object = ${if (isInWorld) "new EventTarget()" else "{}"};
                    object.postMessage = (message) => {
                        if (typeof message !== 'string') throw new TypeError('Katari takes only text');
                        $POST(from + message);
                    };
                    ${if (isInWorld) receiver else ""}
                    window[$name] = object;
                }
            """.trimIndent()
        }
    }

    private class Answered {
        val finding = Mutex()
        var replies = 0
        var context: Context? = null
        var isGone = false
    }

    /** The world and the document that posted a message. */
    data class Sender(val world: String, val document: String)

    class PostedMessage(
        val listener: ExtensionPageListener,
        val text: String,
        val origin: String,
        val isFromMainFrame: Boolean,
        /** Null where the page's own scripts posted it. */
        val sender: Sender?,
    )

    /** A JavaScript context of one of the page's frames. */
    class Context(private val session: DevToolsSession, private val id: Int) {
        suspend fun evaluate(script: String): String? = session.evaluate(script, id)

        /** Hands [text] to the object of the listener [name]. */
        suspend fun post(name: String, text: String) {
            val _ = evaluate("void $WORLD.receivers[${JsonPrimitive(name)}](${JsonPrimitive(text)})")
        }
    }

    private companion object {
        val FIND_TIMEOUT = 30.seconds
    }
}
