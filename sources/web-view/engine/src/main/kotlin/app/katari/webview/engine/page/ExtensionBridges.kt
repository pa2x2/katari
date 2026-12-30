package app.katari.webview.engine.page

import app.katari.core.common.web.ExtensionPageScript
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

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
        val (name, method, arguments) = call.split('\n', limit = 3)
        onCall(BridgeCall(name, method, arguments))
        return true
    }

    private fun bridgeScript(name: String, methods: Set<String>) = """
        {
            ${console.script}
            const stringify = JSON.stringify;
            const json = (value) => {
                try {
                    return stringify(value) ?? 'null';
                } catch (e) {
                    // Such as an object that refers to itself
                    return 'null';
                }
            };
            const bridge = {};
            for (const method of ${JsonArray(methods.map(::JsonPrimitive))}) {
                const call = ${JsonPrimitive("$name\n")} + method + '\n[';
                bridge[method] = function (...values) {
                    let text = call;
                    for (let i = 0; i < values.length; i++) text += (i > 0 ? ',' : '') + json(values[i]);
                    ${ScriptConsole.POST}(text + ']');
                };
            }
            window[${JsonPrimitive(name)}] = bridge;
        }
    """.trimIndent()

    /** A call of [method] of the bridge [name] with [arguments], a JSON array. */
    data class BridgeCall(val name: String, val method: String, val arguments: String)
}
