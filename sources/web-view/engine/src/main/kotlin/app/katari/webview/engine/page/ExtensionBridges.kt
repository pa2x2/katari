package app.katari.webview.engine.page

import app.katari.core.common.web.ExtensionPageScript
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * The objects an extension's web view gives its pages' scripts (`addJavascriptInterface`), whose calls reach the
 * extension. A script at the start of every document of the page's frames puts an object of each name on `window`,
 * whose methods post their name and arguments to the app ([ScriptConsole]).
 *
 * The page's scripts see and may call the objects, as they do on Android, where any frame may call them. Unlike
 * Android's, a call returns nothing and doesn't wait for the extension.
 */
class ExtensionBridges {
    private val console = ScriptConsole()

    /** Gives the documents that load from now on the bridge [name] with [methods] instead of what it had. */
    suspend fun add(name: String, methods: Set<String>, scripts: PageScripts) {
        scripts.add(ExtensionPageScript(bridgeScript(name, methods)))
    }

    suspend fun remove(name: String, scripts: PageScripts) {
        scripts.add(ExtensionPageScript("delete window[${JsonPrimitive(name)}];"))
    }

    /**
     * Hands [onCall] the bridge call the console [message] carries; false where it is one of the page's own console
     * messages.
     */
    fun read(message: String, onCall: (BridgeCall) -> Unit): Boolean {
        val call = console.read(message) ?: return false
        val name = call.getOrNull(0)?.jsonPrimitive?.contentOrNull
        val method = call.getOrNull(1)?.jsonPrimitive?.contentOrNull
        val arguments = call.getOrNull(2) as? JsonArray
        if (name != null && method != null && arguments != null) {
            onCall(BridgeCall(name, method, arguments.toString()))
        } else {
            logcat(LogPriority.WARN) { "An extension page's bridge call couldn't be read" }
        }
        return true
    }

    private fun bridgeScript(name: String, methods: Set<String>) = """
        ${console.script}
        const map = Array.prototype.map;
        const bridge = {};
        const name = ${JsonPrimitive(name)};
        for (const method of ${JsonArray(methods.map(::JsonPrimitive))}) {
            bridge[method] = function (...values) {
                const passed = map.call(values, (value) => value === undefined ? null : value);
                try {
                    ${ScriptConsole.POST}([name, method, passed]);
                } catch (e) {
                    // Such as an object that refers to itself
                    ${ScriptConsole.POST}([name, method, map.call(passed, () => null)]);
                }
            };
        }
        window[name] = bridge;
    """.trimIndent()

    /** A call of [method] of the bridge [name] with [arguments], a JSON array. */
    data class BridgeCall(val name: String, val method: String, val arguments: String)
}
