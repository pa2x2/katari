package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Keeps [ui]'s [VideoPlayerWatchUiState.mousePointer] on the kind of the latest pointer anywhere over the player, seen
 * before the picture or a control takes it.
 */
internal fun Modifier.videoPlayerPointerKind(ui: VideoPlayerWatchUiState): Modifier = pointerInput(ui) {
    awaitPointerEventScope {
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull() ?: continue
            ui.mousePointer = change.type == PointerType.Mouse
        }
    }
}
