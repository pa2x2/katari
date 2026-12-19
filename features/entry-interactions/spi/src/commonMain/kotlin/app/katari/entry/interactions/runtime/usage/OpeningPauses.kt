package app.katari.entry.interactions.runtime.usage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** The session report of the reader or player whose screen this is; null outside one, as in the feed. */
val LocalReadingSessionReport = staticCompositionLocalOf<ReadingSessionReport?> { null }

/**
 * Gives [content] the session's [report] for [WaitsOnUser], and pauses the session's opening while the screen is
 * hidden: nothing is drawn while the app is in the background, its window is minimized or another screen covers it,
 * so what opens would wait on the user coming back.
 */
@Composable
fun ProvideReadingSessionReport(report: ReadingSessionReport?, content: @Composable () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, report) {
        val cause = Any()
        val observer = LifecycleEventObserver { source, _ ->
            if (source.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                report?.resumeOpening(cause)
            } else {
                report?.pauseOpening(cause)
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            report?.resumeOpening(cause)
        }
    }
    CompositionLocalProvider(LocalReadingSessionReport provides report, content)
}

/**
 * Pauses the session's opening while it is composed, for a question, a choice or a failure that waits on the user to
 * answer, pick or try again.
 */
@Composable
fun WaitsOnUser() {
    val report = LocalReadingSessionReport.current
    DisposableEffect(report) {
        val cause = Any()
        report?.pauseOpening(cause)
        onDispose { report?.resumeOpening(cause) }
    }
}
