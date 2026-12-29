package app.katari.webview.engine.page

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import java.security.SecureRandom
import java.util.Base64

/**
 * How the scripts the app adds to a page's documents reach the app: they log what they [post][POST] to the console
 * behind a secret, which Chromium hands the browser's client with the page's own console messages ([read]). It needs no
 * DevTools binding, which Chromium gives only while the Runtime domain is enabled, which pages can tell.
 */
internal class ScriptConsole {
    private val secret = ByteArray(SECRET_BYTES)
        .also(SecureRandom()::nextBytes)
        .let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) + ":" }

    /**
     * Defines [POST], which hands the app an array, for a script that runs before the page's own: it keeps the
     * console's and JSON's functions as they were before those ran.
     */
    val script = """
        const stringify = JSON.stringify;
        const $POST = ((log, secret) => (values) => log(secret + stringify(values)))(
            console.debug.bind(console), ${JsonPrimitive(secret)}
        );
    """.trimIndent()

    /** The array a script posted; null for a console [message] of the page's own. */
    fun read(message: String): JsonArray? {
        if (!message.startsWith(secret)) return null
        return runCatching { Json.parseToJsonElement(message.removePrefix(secret)).jsonArray }
            .getOrDefault(JsonArray(emptyList()))
    }

    companion object {
        const val POST = "post"

        private const val SECRET_BYTES = 16
    }
}
