package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Keeps [ui]'s [VideoPlayerWatchUiState.mousePointer] on the kind of the latest pointer anywhere over the player, seen
 * before the picture or a control takes it. A press changes it only once it is let go: switching the bar's layout
 * under a finger or a button still down would take away the control it pressed before the press could end on it.
 */
internal fun Modifier.videoPlayerPointerKind(ui: VideoPlayerWatchUiState): Modifier = pointerInput(ui) {
    awaitPointerEventScope {
        while (true) {
            val changes = awaitPointerEvent(PointerEventPass.Initial).changes
            if (changes.any { it.pressed }) continue
            val change = changes.firstOrNull() ?: continue
            ui.mousePointer = change.type == PointerType.Mouse
        }
    }
}
