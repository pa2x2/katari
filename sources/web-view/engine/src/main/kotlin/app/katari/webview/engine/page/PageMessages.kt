package app.katari.webview.engine.page

import app.katari.core.common.web.ExtensionPageListener
import app.katari.core.common.web.ExtensionPageScript
import app.katari.webview.engine.devtools.DevToolsSession
import app.katari.webview.engine.devtools.PageTargets
import app.katari.webview.engine.devtools.evaluate
import app.katari.webview.engine.page.PageScripts.Companion.WORLD
import app.katari.webview.engine.page.ScriptConsole.Companion.POST
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.CopyOnWriteArrayList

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
    private val console = ScriptConsole()
    private val listeners = CopyOnWriteArrayList<ExtensionPageListener>()

    // Only on the page's thread: extensions answer one frame over and over
    private var lastFound: Pair<Sender, Context>? = null

    suspend fun listen(listener: ExtensionPageListener, scripts: PageScripts) {
        listeners += listener
        val script = listenerScript(listeners.lastIndex, listener)
        scripts.add(ExtensionPageScript(script, listener.origins, listener.world))
    }

    /**
     * Hands [onMessage] the message a listener's object sent with the console [message]; false where it is one of the
     * page's own console messages.
     */
    fun read(message: String, onMessage: (PostedMessage) -> Unit): Boolean {
        val posted = console.read(message) ?: return false
        val listener = posted.getOrNull(0)?.jsonPrimitive?.int?.let(listeners::getOrNull)
        if (listener == null) {
            logcat(LogPriority.WARN) { "An extension page's message couldn't be read" }
            return true
        }
        val (text, origin, isMainFrame, document) = posted.drop(1).map { it.jsonPrimitive }
        onMessage(
            PostedMessage(
                listener = listener,
                text = text.content,
                origin = origin.content,
                isFromMainFrame = isMainFrame.boolean,
                sender = listener.world?.let { Sender(it, document.content) },
            ),
        )
        return true
    }

    /** Where [sender] runs its scripts; null once its frame shows another document. */
    suspend fun find(sender: Sender, targets: PageTargets): Context? {
        lastFound?.let { (found, context) -> if (found == sender && context.isOf(sender)) return context }
        for (session in targets.frameSessions) {
            val tree = session.call("Page.getFrameTree")?.get("frameTree")?.jsonObject ?: continue
            for (frame in tree.frameIds()) {
                // The world the frame already has by that name
                val world = session.call(
                    "Page.createIsolatedWorld",
                    buildJsonObject {
                        put("frameId", frame)
                        put("worldName", sender.world)
                    },
                )
                val id = world?.get("executionContextId")?.jsonPrimitive?.int ?: continue
                val context = Context(session, id)
                if (context.isOf(sender)) {
                    lastFound = sender to context
                    return context
                }
            }
        }
        return null
    }

    private suspend fun Context.isOf(sender: Sender): Boolean =
        evaluate("globalThis.$WORLD?.document") == JsonPrimitive(sender.document).toString()

    private fun JsonObject.frameIds(): List<String> = buildList {
        this@frameIds["frame"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull?.let(::add)
        this@frameIds["childFrames"]?.jsonArray?.forEach { addAll(it.jsonObject.frameIds()) }
    }

    private fun listenerScript(index: Int, listener: ExtensionPageListener): String {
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
            ${console.script}
            const from = [origin, window === top, ${if (isInWorld) "$WORLD.document" else "''"}];
            const object = ${if (isInWorld) "new EventTarget()" else "{}"};
            object.postMessage = (message) => {
                if (typeof message !== 'string') throw new TypeError('Katari takes only text');
                $POST([$index, message, ...from]);
            };
            ${if (isInWorld) receiver else ""}
            window[$name] = object;
        """.trimIndent()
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
}
