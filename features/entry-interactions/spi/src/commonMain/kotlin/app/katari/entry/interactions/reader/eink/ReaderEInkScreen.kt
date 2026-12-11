package app.katari.entry.interactions.reader.eink

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.theme.EInkScreen

/**
 * Shows a reader's [content] as on an e-ink screen while its e-ink setting is on, where every frame of motion would
 * leave a ghost and a translucent fill turns grey: pages turn and bars come and go at once, waits show a still
 * indicator, and the bars and other panels over the page are solid. Each of a reader's Compose roots wraps its content
 * in it.
 */
@Composable
fun ReaderEInkScreen(state: EInkRefreshState, content: @Composable () -> Unit) {
    EInkScreen(on = state.collectScreenOn(), content = content)
}
