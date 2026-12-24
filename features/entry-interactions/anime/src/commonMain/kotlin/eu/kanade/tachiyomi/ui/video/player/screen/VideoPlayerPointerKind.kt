package eu.kanade.tachiyomi.ui.video.player.screen

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import app.katari.presentation.kit.focus.ViewerBarsFocus

/**
 * Keeps [ui]'s [VideoPlayerWatchUiState.mousePointer] on the kind of the latest pointer anywhere over the player, seen
 * before the picture or a control takes it. A press changes it only once it is let go: switching the bar's layout
 * under a finger or a button still down would take away the control it pressed before the press could end on it.
 * A mouse that moves also lets [bars] go, which the keyboard held up.
 */
internal fun Modifier.videoPlayerPointerKind(
    ui: VideoPlayerWatchUiState,
    bars: ViewerBarsFocus,
): Modifier = pointerInput(ui, bars) {
    awaitPointerEventScope {
        var mouseAt: Offset? = null
        while (true) {
            val changes = awaitPointerEvent(PointerEventPass.Initial).changes
            changes.firstOrNull { it.type == PointerType.Mouse }?.let { mouse ->
                // What moves under a mouse that rests is reported as its movement too
                if (mouseAt != null && mouseAt != mouse.position) bars.release()
                mouseAt = mouse.position
            }
            if (changes.any { it.pressed }) continue
            val change = changes.firstOrNull() ?: continue
            ui.mousePointer = change.type == PointerType.Mouse
        }
    }
}
