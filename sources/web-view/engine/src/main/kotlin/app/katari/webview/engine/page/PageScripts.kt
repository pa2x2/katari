package app.katari.webview.engine.page

import app.katari.core.common.web.ExtensionPageScript
import app.katari.core.common.web.ExtensionPageScript.Moment
import app.katari.core.common.web.WebOriginRules
import app.katari.webview.engine.devtools.PageTargets
import app.katari.webview.engine.devtools.TargetSession
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * The scripts the app and an extension run in every document of a page's frames, those of other sites among them, in
 * the order they were added. Added scripts stay for as long as the page does.
 *
 * Each isolated world starts with a script of the app's own, which gives its documents a [name][WORLD] to be found by
 * and tells its scripts [scale] pixels per CSS pixel, the scale extensions measure their web views at, whatever scale a
 * window that shows the page draws it at.
 */
class PageScripts(private val targets: PageTargets, private val scale: Double) {
    private val scripts = mutableListOf<JsonObject>()
    private val frames = mutableListOf<TargetSession>()
    private val worlds = HashSet<String>()

    /** Has the page take scripts, before it is given any and before its targets are [watched][PageTargets.watch]. */
    suspend fun enable() {
        targets.onStart { target ->
            if (!target.isFrame) return@onStart
            // Scripts run only where the Page domain is enabled
            target.send(ENABLE)
            synchronized(this) {
                scripts.forEach { target.send(ADD, it) }
                frames.removeAll { it.isClosed }
                frames += target
            }
        }
        if (targets.page.call(ENABLE) == null) logcat(LogPriority.WARN) { "An extension page's scripts won't run" }
    }

    suspend fun add(script: ExtensionPageScript) {
        script.world?.let { world -> if (worlds.add(world)) add(worldScript(), world) }
        add(script.wrapped(), script.world)
    }

    private suspend fun add(source: String, world: String?) {
        val parameters = buildJsonObject {
            put("source", source)
            world?.let { put("worldName", it) }
        }
        synchronized(this) {
            scripts += parameters
            frames.forEach { it.send(ADD, parameters) }
        }
        // Awaited, so that a page loaded after this has the script
        if (targets.page.call(ADD, parameters) == null) {
            logcat(LogPriority.WARN) { "An extension page's script wasn't added" }
        }
    }

    // As it is wherever it can be, as what it declares is the world's then. In braces, only what it declares with `var`
    // or as a function still is, and nothing at a document's end.
    private fun ExtensionPageScript.wrapped(): String {
        if (origins === WebOriginRules.EVERY_SITE && moment == Moment.DOCUMENT_START) return source
        val body = when (moment) {
            Moment.DOCUMENT_START -> source
            Moment.DOCUMENT_END ->
                """
                    ((run) => {
                        if (document.readyState !== 'loading') run();
                        else document.addEventListener('DOMContentLoaded', run, { once: true });
                    })(() => {
                """.trimIndent() + "\n$source\n})"
        }
        return "if (${origins.script}) {\n$body\n}"
    }

    private fun worldScript() = """
        Object.defineProperty(globalThis, 'devicePixelRatio', { get: () => $scale });
        globalThis.$WORLD = {
            document: crypto.getRandomValues(new Uint32Array(4)).join('-'),
            receivers: {},
        };
    """.trimIndent()

    companion object {
        /**
         * What an isolated world knows itself by: the `document` it belongs to, by an id no other document has, and the
         * `receivers` of the messages posted to it.
         */
        internal const val WORLD = "katariWorld"

        private const val ENABLE = "Page.enable"
        private const val ADD = "Page.addScriptToEvaluateOnNewDocument"
    }
}

/** Whether these rules allow the document a script runs in, as an expression of the script's. */
internal val WebOriginRules.script: String
    get() = "new RegExp(${JsonPrimitive(pattern)}).test(origin)"
