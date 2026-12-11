package app.katari.entry.interactions.reader.eink

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.theme.StillMotion

/**
 * Holds a reader's [content] still while it shows on an e-ink screen, where every frame of motion would leave a ghost:
 * pages turn and bars come and go at once, and waits show a still indicator. Each of a reader's Compose roots wraps its
 * content in it.
 */
@Composable
fun EInkStillMotion(state: EInkRefreshState, content: @Composable () -> Unit) {
    StillMotion(still = state.collectScreenOn(), content = content)
}
