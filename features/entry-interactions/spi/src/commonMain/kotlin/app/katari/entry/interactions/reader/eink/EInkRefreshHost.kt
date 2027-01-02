package app.katari.entry.interactions.reader.eink

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.katari.presentation.kit.theme.PageOverlayColors
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * Refreshes the e-ink panel whenever [state] asks: by the device's own full refresh where it has one, and otherwise by
 * covering its place in the reader with the flash colour for the flash duration. Composed in the reader's window,
 * which is the one the device's refresh redraws.
 */
@Composable
fun EInkRefreshHost(
    state: EInkRefreshState,
    modifier: Modifier = Modifier,
) {
    val currentPanelRefresh by rememberUpdatedState(state.panel?.fullRefresh())
    var flash by remember { mutableStateOf<Color?>(null) }
    val refreshes = state.refreshes
    // The count outlives the host, which leaves while a reader loads again: only refreshes asked for while it shows run
    val countWhenShown = remember { refreshes }
    LaunchedEffect(refreshes) {
        if (refreshes == countWhenShown) return@LaunchedEffect
        val refreshPanel = currentPanelRefresh
        if (refreshPanel != null) {
            // The turned page has to reach the panel before it is refreshed
            withFrameNanos {}
            refreshPanel()
            return@LaunchedEffect
        }
        val half = state.preferences.flashDurationMillis.get().milliseconds / 2
        val color = state.preferences.flashColor.get()
        flash = if (color == EInkFlashColor.BLACK) PageOverlayColors.flashDark else PageOverlayColors.flashLight
        delay(half)
        if (color == EInkFlashColor.WHITE_BLACK) flash = PageOverlayColors.flashDark
        delay(half)
        flash = null
    }
    flash?.let { color ->
        Canvas(modifier.fillMaxSize()) { drawRect(color) }
    }
}
