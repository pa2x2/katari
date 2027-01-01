package app.katari.presentation.kit.pager

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.pointer.touchpadScroll

/**
 * Scrolling along the pages, by a wheel or a touchpad's two fingers, turns them one at a time as [turns] counts them.
 * Compose's pager would scroll a distance for each notch instead, and a swipe is worth several notches, so one swipe
 * skipped several pages.
 *
 * Each page takes only the scrolling its own content left over, so a row or a list inside a page scrolls first. [turns]
 * belongs to the pager, not the page, so the rest of a swipe still counts as the same swipe once the next page has
 * slid under the pointer. [turn] goes that many pages on, or back for a negative count, and returns false where there
 * is no page to go to. It has to run the turn in a scope of the pager's: the page a turn starts on leaves the pager as
 * the turn ends, and its pointer input goes with it.
 */
internal fun Modifier.pageWheel(
    turns: WheelTurns,
    orientation: Orientation,
    layoutDirection: LayoutDirection,
    turn: (pages: Int) -> Boolean,
): Modifier = pointerInput(turns, orientation, layoutDirection, turn) {
    val nextIsBefore = orientation == Orientation.Horizontal && layoutDirection == LayoutDirection.Rtl
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            if (event.type != PointerEventType.Scroll) continue
            val change = event.changes.firstOrNull()?.takeUnless { it.isConsumed } ?: continue
            val delta = change.scrollDelta
            val along = if (orientation == Orientation.Vertical) delta.y else delta.x
            if (along == 0f) continue
            change.consume()
            turns.onScroll(Offset(along, 0f), change.uptimeMillis, event.touchpadScroll) { notches ->
                val step = notches.x.toInt()
                val turned = step != 0 && turn(if (nextIsBefore) -step else step)
                if (turned) Offset(step.toFloat(), 0f) else Offset.Zero
            }
        }
    }
}
