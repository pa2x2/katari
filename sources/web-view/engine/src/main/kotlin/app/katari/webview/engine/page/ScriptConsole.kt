package app.katari.webview.engine.page

import kotlinx.serialization.json.JsonPrimitive
import java.security.SecureRandom
import java.util.Base64

/**
 * How a script the app adds to a page's documents reaches the app: it logs the text it [posts][POST] to the console
 * behind a secret, which Chromium hands the browser's client with the page's own console messages ([read]). It needs no
 * DevTools binding, which Chromium gives only while the Runtime domain is enabled, which pages can tell.
 *
 * The page's scripts may change any object the script's own code touches, down to how an array turns into JSON, so what
 * the app is to believe is put together before they run, and joined to theirs as texts.
 */
internal class ScriptConsole {
    private val secret = ByteArray(SECRET_BYTES)
        .also(SecureRandom()::nextBytes)
        .let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) + ":" }

    /** Defines [POST], which hands the app a text, for a script that runs before the page's own. */
    val script = """
        const $POST = ((log, secret) => (text) => log(secret + text))(
            console.debug.bind(console), ${JsonPrimitive(secret)}
        );
    """.trimIndent()

    /** The text a script posted; null for a console [message] of the page's own. */
    fun read(message: String): String? = if (message.startsWith(secret)) message.substring(secret.length) else null

    companion object {
        const val POST = "post"

        private const val SECRET_BYTES = 16
    }
}
