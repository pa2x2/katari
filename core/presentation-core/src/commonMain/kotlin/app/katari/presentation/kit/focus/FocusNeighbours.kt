package app.katari.presentation.kit.focus

import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.requireLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.max
import kotlin.math.min

/**
 * The controls an arrow key in [direction] may go to from [from], nearest first, once the area that is in has nothing
 * more that way. Compose looks through the groups controls are in by the groups' own bounds, so it passes over a page
 * that starts under a see-through bar and goes to the sidebar instead.
 *
 * Up and Down don't go to the sidebar or away from it, and from a scrolled [page] they stay in its column, but for the
 * buttons of the bar above it.
 */
internal fun Collection<FocusPlaceNode>.neighbours(
    from: FocusPlaceNode,
    page: FocusAreaState?,
    direction: FocusDirection,
): List<FocusPlaceNode> {
    val start = from.bounds()
    val row = from.row()
    val vertical = direction == FocusDirection.Up || direction == FocusDirection.Down
    val column = page?.takeIf { vertical && it.isPageContent }?.contentBounds()
    val besidePage = page?.isBesidePage == true
    val straight = !vertical || (direction == FocusDirection.Up && page?.isPageContent != true)
    return filter { it !== from && (page == null || it.outerArea() !== page) }
        // A row's own buttons are reached from the row
        .filter { place -> place.row().let { it == null || it === row } }
        .map { it to it.bounds() }
        .filter { (place, bounds) ->
            val inBar = direction == FocusDirection.Up && place.area == null && column != null
            val reachable = if (vertical) {
                (place.outerArea()?.isBesidePage == true) == besidePage
            } else {
                // Only another part of the page, or what is beside it, is reached past what isn't level with it. From a
                // button in a bar, the page under it is reached with Down.
                val to = place.outerArea()
                to?.isBesidePage == true || (page != null && to?.isPageContent == true) ||
                    bounds.gapAcross(start, vertical) == 0f
            }
            !bounds.isEmpty && bounds.isPast(start, direction) && reachable &&
                (column == null || inBar || bounds.gapAcross(column, vertical) == 0f)
        }
        .sortedWith(
            compareBy(
                // To the side what is level with it comes first, and from a button floating over the page what is
                // straight above it, however near something else is
                { (_, bounds) -> straight && bounds.gapAcross(start, vertical) > 0f },
                { (_, bounds) -> bounds.distance(start, direction, vertical) },
                { (place, _) -> place.kind != FocusPlaceKind.Selected },
                { (_, bounds) -> (bounds.center - start.center).getDistanceSquared() },
            ),
        )
        .map { it.first }
}

/** Whether [page] has something level with [from], where [direction] is to the side. True for up and down. */
internal fun Collection<FocusPlaceNode>.hasLevel(
    from: FocusPlaceNode,
    page: FocusAreaState,
    direction: FocusDirection,
): Boolean {
    if (direction != FocusDirection.Left && direction != FocusDirection.Right) return true
    val start = from.bounds()
    return any { place ->
        place !== from && place.outerArea() === page &&
            place.bounds().let {
                !it.isEmpty && it.isPast(start, direction) &&
                    it.gapAcross(start, vertical = false) == 0f
            }
    }
}

/**
 * The control an arrow key to the side goes to within [from]'s row, such as from a chapter to its download button: in
 * from the row to its buttons, along them, and back to the row past the first. Null where the key leaves the row.
 */
internal fun Collection<FocusPlaceNode>.neighbourInRow(
    from: FocusPlaceNode,
    direction: FocusDirection,
): FocusPlaceNode? {
    val inwards = if (from.requireLayoutDirection() ==
        LayoutDirection.Ltr
    ) {
        FocusDirection.Right
    } else {
        FocusDirection.Left
    }
    if (direction != FocusDirection.Left && direction != FocusDirection.Right) return null
    val row = from.row()
    val buttons = filter { it !== from && it.row() === (row ?: from) }.map { it to it.bounds() }
    val ahead = if (row == null) {
        buttons.takeIf { direction == inwards }.orEmpty()
    } else {
        buttons.filter { (_, bounds) -> bounds.isPast(from.bounds(), direction) }
    }
    val nearest = if (direction == FocusDirection.Right) {
        ahead.minByOrNull { (_, bounds) -> bounds.left }
    } else {
        ahead.maxByOrNull { (_, bounds) -> bounds.right }
    }
    return nearest?.first ?: row?.takeIf { direction != inwards }
}

private fun Rect.isPast(start: Rect, direction: FocusDirection): Boolean = when (direction) {
    FocusDirection.Up -> center.y < start.top
    FocusDirection.Down -> center.y > start.bottom
    FocusDirection.Left -> center.x < start.left
    FocusDirection.Right -> center.x > start.right
    else -> false
}

/** How far apart the two are across the direction of the key; 0 where one is straight ahead of the other. */
private fun Rect.gapAcross(other: Rect, vertical: Boolean): Float =
    if (vertical) gap(left, right, other.left, other.right) else gap(top, bottom, other.top, other.bottom)

private fun gap(start: Float, end: Float, otherStart: Float, otherEnd: Float): Float =
    (max(start, otherStart) - min(end, otherEnd)).coerceAtLeast(0f)

private fun Rect.distance(start: Rect, direction: FocusDirection, vertical: Boolean): Float {
    val ahead = when (direction) {
        FocusDirection.Up -> start.top - bottom
        FocusDirection.Down -> top - start.bottom
        FocusDirection.Left -> start.left - right
        else -> left - start.right
    }.coerceAtLeast(0f)
    val aside = gapAcross(start, vertical)
    return AHEAD_WEIGHT * ahead * ahead + aside * aside
}

// What Compose weighs the two by, though it measures from middle to middle: from a field as wide as the page, that passes
// over the short tabs above it
private const val AHEAD_WEIGHT = 13f
