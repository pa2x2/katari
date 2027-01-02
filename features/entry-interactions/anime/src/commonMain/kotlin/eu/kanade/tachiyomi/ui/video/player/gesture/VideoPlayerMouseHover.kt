package eu.kanade.tachiyomi.ui.video.player.gesture

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.areAnyPressed
import androidx.compose.ui.input.pointer.pointerInput

/**
 * A mouse moving over the picture without a button held shows the controls, as where a mouse is the
 * input ([videoPlayerMouse]); its clicks stay the touch gestures'.
 */
internal fun Modifier.videoPlayerMouseHover(target: VideoPlayerInputTarget): Modifier = pointerInput(target) {
    awaitPointerEventScope {
        // On Android hover moves come with no previous position of their own, so a move is told from the last one seen
        var last: Offset? = null
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull() ?: continue
            if (event.type != PointerEventType.Move || change.type != PointerType.Mouse ||
                event.buttons.areAnyPressed
            ) {
                last = null
                continue
            }
            val moved = last?.let { it != change.position } ?: false
            last = change.position
            if (moved) target.registerControllerInteraction(showControls = true)
        }
    }
}
