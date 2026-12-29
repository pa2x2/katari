package app.katari.webview.jcef.runtime

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.cef.CefApp
import kotlin.time.Duration.Companion.seconds

/**
 * One start of Chromium, which the pages opened on it live and end with. Chromium's server may end while the app runs,
 * as when it crashed or the system ended it; every page on it went with it then, and nothing tells them but this.
 */
class RunningChromium internal constructor(val app: CefApp, private val lost: CompletableDeferred<Unit>) {
    /** Whether this Chromium's server has ended. */
    val isLost: Boolean
        get() = lost.isCompleted

    /**
     * Runs [page], a page on this Chromium, until it returns or the server ends; whether the server ended, and the page
     * with it. JCEF's calls throw as they find the server gone, whatever the page is doing then, such as still opening.
     */
    suspend fun show(page: suspend CoroutineScope.() -> Unit): Boolean {
        try {
            coroutineScope {
                val watch = launch {
                    lost.await()
                    this@coroutineScope.cancel()
                }
                page()
                watch.cancel()
            }
            return false
        } catch (e: RuntimeException) {
            // The page was closed, not cancelled for the server's end
            currentCoroutineContext().ensureActive()
            // Another thread that found the server gone may still be on its way to tell
            val _ = withTimeoutOrNull(LOSS_TOLD_TIMEOUT) { lost.await() }
            if (!isLost) throw e
            return true
        }
    }

    private companion object {
        val LOSS_TOLD_TIMEOUT = 1.seconds
    }
}
