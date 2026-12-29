package app.katari.webview.jcef.runtime

/**
 * [call]'s answer, or null where Chromium's server has ended, as after a crash. JCEF fails the first call that finds
 * the server gone, then answers each call with null, which its own methods unbox. The app stops calling once the
 * runtime learns of it, so only calls made as the server ends get here.
 */
internal inline fun <T> whileServerRuns(call: () -> T): T? = try {
    call()
} catch (_: IllegalStateException) {
    null
} catch (_: NullPointerException) {
    null
}
