package app.katari.entry.viewer.chrome.ui.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import app.katari.core.platform.currentPlatformContext
import app.katari.core.platform.power.ScreenIdleInhibitor
import kotlinx.coroutines.delay

/**
 * Keeps the screen awake while a viewer is [active], such as a video playing, in the window this is composed in, while
 * that window is shown, or [evenWhenHidden], as when a video plays in a window of its own. A minimised or hidden window
 * lets the screen lock, as nobody is looking at it, even while a video's sound plays on. The screen is let go of only
 * once that has lasted a moment, as switching to full screen hides the window for an instant and an episode change
 * stops playing for one. [reason] is what the system lists as keeping the screen awake.
 */
@Composable
fun KeepScreenAwake(
    active: Boolean,
    reason: String,
    inhibitor: ScreenIdleInhibitor,
    evenWhenHidden: Boolean = false,
) {
    val shown = windowShown() ?: return
    val context = currentPlatformContext()
    val keepsAwake = active && (shown || evenWhenHidden)
    val hold = remember { ScreenHold() }
    LaunchedEffect(keepsAwake) {
        if (keepsAwake) {
            if (hold.current == null) hold.current = inhibitor.keepAwake(context, reason)
        } else {
            delay(RELEASE_DELAY_MS)
            hold.release()
        }
    }
    DisposableEffect(hold) {
        onDispose(hold::release)
    }
}

/** Whether the window this is composed in is shown on screen; null where the composition has no window. */
@Composable
internal expect fun windowShown(): Boolean?

private class ScreenHold {
    var current: AutoCloseable? = null

    fun release() {
        current?.close()
        current = null
    }
}

private const val RELEASE_DELAY_MS = 1_500L
