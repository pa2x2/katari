package app.katari.entry.interactions.reader.eink

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import app.katari.presentation.kit.gesture.isTakenAway
import kotlin.math.abs

/**
 * Turns a reader's pages on a swipe while it shows on an e-ink screen, where a page that follows the finger would leave
 * a ghost of each step: the pager stays put while the finger moves and turns once it lets go. [onSwipe] gets 1 for a
 * swipe toward the start of the pager's axis ([vertical] or not), up or left, which brings the next slot of a pager laid
 * out the usual way, and -1 for the other way. A swipe something under it used, such as a zoomed page panning or a
 * selection handle, one the system took over, such as Android's Back swipe, or one made with more than one finger turns
 * nothing. A swipe calls the [onSwipe] of the latest composition, which follows the reading direction and the reader's
 * motion as they change.
 */
@Composable
fun Modifier.eInkSwipeTurns(state: EInkRefreshState, vertical: Boolean, onSwipe: (Int) -> Unit): Modifier {
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    return pointerInput(state, vertical) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!state.screenOn) return@awaitEachGesture
            var travel = Offset.Zero
            var used = false
            do {
                val event = awaitPointerEvent()
                if (event.changes.count { it.pressed } > 1) used = true
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isTakenAway()) used = true
                val moved = change.positionChangeIgnoreConsumed()
                if (moved != Offset.Zero) {
                    if (change.isConsumed) used = true else travel += moved
                }
            } while (change.pressed)
            val along = if (vertical) travel.y else travel.x
            val across = if (vertical) travel.x else travel.y
            if (!used && abs(along) > viewConfiguration.touchSlop && abs(along) > abs(across)) {
                currentOnSwipe(if (along < 0) 1 else -1)
            }
        }
    }
}
