package app.katari.webview.engine.devtools

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * What a page runs in: the [page]'s own process and, each a DevTools target of its own, the frames of other sites, such
 * as a challenge's, and the workers. What a page's session sets, such as a user agent or a script, stops at the page's
 * own process, so each target is held at its start until it has been [set up][onStart] too, and is watched for targets
 * of its own in turn.
 *
 * A service worker is no target of the page's.
 */
class PageTargets(val page: DevToolsSession) {
    private val setUps = CopyOnWriteArrayList<(TargetSession) -> Unit>()

    // By their sessions' ids, which are unique across the page's targets
    private val targets = ConcurrentHashMap<String, TargetSession>()

    /** The sessions the page's frames are found in, its own first. */
    val frameSessions: List<DevToolsSession>
        get() = listOf(page) + targets.values.filter { it.isFrame }

    /**
     * Has [setUp] run for each target that starts from now on, before it runs anything. It must only
     * [send][DevToolsSession.send], as it runs on the thread the target's answers come on.
     */
    internal fun onStart(setUp: (TargetSession) -> Unit) {
        setUps += setUp
    }

    /** Starts watching for targets, once what sets them up is there; one that started before stays as it is. */
    suspend fun watch() {
        listen(page)
        if (page.call(AUTO_ATTACH_METHOD, AUTO_ATTACH) == null) {
            logcat(LogPriority.WARN) { "The page's frames of other sites won't be set up" }
        }
    }

    private fun listen(session: DevToolsSession) {
        session.onEvent { method, parameters ->
            val id = parameters.string("sessionId") ?: return@onEvent
            when (method) {
                "Target.attachedToTarget" -> {
                    val type = parameters["targetInfo"]?.jsonObject?.string("type")
                    val target = TargetSession(session, id, isFrame = type == "page" || type == "iframe")
                    targets[id] = target
                    start(target, isHeld = parameters["waitingForDebugger"]?.jsonPrimitive?.boolean == true)
                }
                "Target.detachedFromTarget" -> targets[id]?.let(::end)
                "Target.receivedMessageFromTarget" ->
                    parameters.string("message")
                        ?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }
                        ?.let { targets[id]?.receive(it) }
            }
        }
    }

    private fun start(target: TargetSession, isHeld: Boolean) {
        listen(target)
        setUps.forEach { it(target) }
        target.send(AUTO_ATTACH_METHOD, AUTO_ATTACH)
        if (isHeld) target.send("Runtime.runIfWaitingForDebugger")
    }

    // Nothing tells of the end of the targets it started, as that would come through it
    private fun end(target: TargetSession) {
        targets.remove(target.id)
        target.close()
        targets.values.filter { it.parent === target }.forEach(::end)
    }

    private companion object {
        const val AUTO_ATTACH_METHOD = "Target.setAutoAttach"

        val AUTO_ATTACH = buildJsonObject {
            put("autoAttach", true)
            put("waitForDebuggerOnStart", true)
            put("flatten", false)
        }
    }
}

internal fun JsonObject.string(name: String): String? = get(name)?.jsonPrimitive?.contentOrNull
