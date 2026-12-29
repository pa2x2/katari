package app.katari.presentation.kit.pager

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Velocity
import app.katari.presentation.kit.gesture.isTakenAway
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs

/**
 * A mouse pointer resting near a leaf's outer corner lifts it, and a press there is the leaf's: a click turns it and a
 * drag holds it. The press is taken before the pages see it, so nothing of theirs, such as selecting text, starts there.
 */
internal suspend fun PointerInputScope.liftedCorners(state: PageTurnState, scope: CoroutineScope) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull() ?: continue
            if (change.type != PointerType.Mouse) continue
            when {
                event.type == PointerEventType.Exit -> state.hoverAt(null, scope)
                event.type == PointerEventType.Press -> {
                    val page = state.liftedCornerAt(change.position)
                    if (page != null && event.buttons.isPrimaryPressed) holdCorner(state, scope, change, page)
                }
                !change.pressed -> state.hoverAt(change.position, scope)
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.holdCorner(
    state: PageTurnState,
    scope: CoroutineScope,
    down: PointerInputChange,
    page: Int,
) {
    down.consume()
    val velocity = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
    var drag: LeafDrag? = null
    try {
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return
            if (change.isTakenAway()) return
            change.consume()
            if (!change.pressed) {
                val held = drag
                drag = null
                if (held != null) {
                    state.release(held, velocity.calculateVelocity(), cancelled = false)
                } else {
                    state.clickCorner(page, scope)
                }
                return
            }
            velocity.addPosition(change.uptimeMillis, change.position)
            val held = drag ?: run {
                if ((change.position - down.position).getDistance() <= viewConfiguration.touchSlop) {
                    null
                } else {
                    state.startDrag(down.position, change.position, scope) ?: return
                }
            } ?: continue
            drag = held
            state.dragTo(held, change.position)
        }
    } finally {
        drag?.let { state.release(it, Velocity.Zero, cancelled = true) }
    }
}

/**
 * A drag the pages leave alone holds a leaf and turns it; one a page takes, such as a zoomed page panning or text being
 * selected, stays the page's, and one that goes only up or down turns nothing. A second finger lets the leaf fall back,
 * and so does the system taking the drag over, as Android's Back swipe does.
 */
internal suspend fun PointerInputScope.leafDrags(state: PageTurnState, scope: CoroutineScope) {
    awaitEachGesture {
        // A page's tap takes every touch press, so only a taken move keeps the drag the page's, as a held corner's are
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
        val velocity = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
        var drag: LeafDrag? = null
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (event.changes.count { it.pressed } > 1 || change.isTakenAway()) return@awaitEachGesture
                if (!change.pressed) {
                    drag?.let { state.release(it, velocity.calculateVelocity(), cancelled = false) }
                    drag = null
                    return@awaitEachGesture
                }
                velocity.addPosition(change.uptimeMillis, change.position)
                val held = drag ?: run {
                    if (change.isConsumed) return@awaitEachGesture
                    // As with a sliding pager, only sideways travel counts, so a slanted swipe turns as a level one does
                    if (abs(change.position.x - down.position.x) <= viewConfiguration.touchSlop) {
                        null
                    } else {
                        state.startDrag(down.position, change.position, scope) ?: return@awaitEachGesture
                    }
                } ?: continue
                drag = held
                state.dragTo(held, change.position)
                change.consume()
            }
        } finally {
            drag?.let { state.release(it, Velocity.Zero, cancelled = true) }
        }
    }
}
