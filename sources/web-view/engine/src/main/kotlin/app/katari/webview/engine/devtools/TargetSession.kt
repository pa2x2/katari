package app.katari.webview.engine.devtools

import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * A session with a target that the page, or another of its targets, started: [parent] is the session with the one that
 * did. JCEF's DevTools calls name no session, so the target's calls go wrapped in the parent's
 * `Target.sendMessageToTarget`, and what it tells comes back wrapped the same way, to [receive].
 */
internal class TargetSession(
    val parent: DevToolsSession,
    val id: String,
    /** Whether it is a frame, rather than a worker. */
    val isFrame: Boolean,
) : DevToolsSession {
    private val messageIds = AtomicInteger()
    private val answers = ConcurrentHashMap<Int, CompletableDeferred<JsonObject?>>()
    private val listeners = CopyOnWriteArrayList<(String, JsonObject) -> Unit>()

    @Volatile
    var isClosed = false
        private set

    override fun send(method: String, parameters: JsonObject) = send(messageIds.incrementAndGet(), method, parameters)

    override suspend fun call(method: String, parameters: JsonObject): JsonObject? {
        val messageId = messageIds.incrementAndGet()
        val answer = CompletableDeferred<JsonObject?>()
        answers[messageId] = answer
        try {
            send(messageId, method, parameters)
            // Closed before the answer was awaited, when closing ended none
            if (isClosed) return null
            return answer.await()
        } finally {
            answers.remove(messageId)
        }
    }

    private fun send(messageId: Int, method: String, parameters: JsonObject) {
        val message = buildJsonObject {
            put("id", messageId)
            put("method", method)
            put("params", parameters)
        }
        parent.send(
            "Target.sendMessageToTarget",
            buildJsonObject {
                put("sessionId", id)
                put("message", message.toString())
            },
        )
    }

    /** Takes [message], an answer to one of the target's calls or an event. */
    fun receive(message: JsonObject) {
        val method = message.string("method")
        if (method != null) {
            val parameters = message["params"] as? JsonObject ?: JsonObject(emptyMap())
            listeners.forEach { it(method, parameters) }
        } else {
            // Without a result, Chromium refused the call
            message["id"]?.jsonPrimitive?.int?.let(answers::get)?.complete(message["result"] as? JsonObject)
        }
    }

    override fun onEvent(listener: (method: String, parameters: JsonObject) -> Unit) {
        listeners += listener
    }

    /** The target is gone, which leaves its calls without an answer. */
    override fun close() {
        isClosed = true
        answers.values.forEach { it.complete(null) }
    }
}
