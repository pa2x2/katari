package app.katari.presentation.kit.focus

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusEnterExitScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.TraversableNode.Companion.TraverseDescendantsAction
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.node.traverseDescendants
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.shortcut.KeyPress
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/** What is in a [FocusArea] and where the keyboard goes in it. */
internal class FocusAreaState(last: Offset? = null) {
    var scroller: FocusScroller? = null
    var topInset: Dp = 0.dp
    var bottomInset: Dp = 0.dp
    var oneStop = false
    var isPageContent = false
    var isBesidePage = false
    var hasFocus = false

    val before = FocusRequester()
    val after = FocusRequester()

    /** Whether an arrow key looks for a neighbour in the area only. */
    var held = false

    /** Whether Tab is on its way out, the only time the edges take focus. */
    var leaving = false
        private set

    /**
     * The middle of what focus was last on in here, for a page that is come back to. The title itself is gone by then:
     * a page is put together again, where it was scrolled to.
     */
    var last: Offset? = last
        private set

    val node: Modifier = FocusAreaElement(this)
    private var attached: FocusAreaNode? = null
    private var paging: Job? = null

    // The title Tab left, for when it comes back
    private var left: FocusPlaceNode? = null

    val bounds: Rect get() = attached?.takeIf { it.isAttached }?.requireLayoutCoordinates()?.boundsInWindow()
        ?: Rect.Zero

    /**
     * The part of the window with something to put focus on. A list's own bounds reach under the sidebar, so a drag
     * beside its rows scrolls it.
     */
    fun contentBounds(): Rect? = places()
        .map { it.bounds() }
        .filterNot { it.isEmpty }
        .reduceOrNull { all, next ->
            Rect(
                min(all.left, next.left),
                min(all.top, next.top),
                max(all.right, next.right),
                max(all.bottom, next.bottom),
            )
        }

    /** Whether it is a list of titles or chapters itself, rather than something with a shelf of them. */
    fun hasTitles(): Boolean = places().any { it.kind == FocusPlaceKind.ListItem && it.area === this }

    fun attach(node: FocusAreaNode) {
        attached = node
    }

    fun detach(node: FocusAreaNode) {
        if (attached === node) attached = null
    }

    fun onFocused(place: FocusPlaceNode) {
        last = rectOf(place).center
    }

    fun forgetLast() {
        last = null
    }

    /** Puts focus on the first title in view, or on the first control where there are no titles. */
    fun focusStart(): Boolean {
        val shown = inView()
        val first = shown.firstOrNull { it.kind == FocusPlaceKind.ListItem }
            ?: shown.firstOrNull()
            ?: places().firstOrNull()
        return first?.requestFocus() ?: false
    }

    /** Puts focus where it last was. False where it hasn't been in here. */
    fun focusLast(): Boolean {
        val last = last ?: return false
        return inView().minByOrNull { (rectOf(it).center - last).getDistanceSquared() }?.requestFocus() ?: false
    }

    /** Tab and Shift+Tab coming in from outside; other keys go to the nearest control by themselves. */
    fun onEnter(scope: FocusEnterExitScope) {
        val forward = when (scope.requestedFocusDirection) {
            FocusDirection.Next -> true
            FocusDirection.Previous -> false
            else -> return
        }
        val places = places()
        val met = (if (forward) places.firstOrNull() else places.lastOrNull()) ?: return
        if (met.isPassed()) returnToPassed()
    }

    /** Runs Tab, or Shift+Tab when [back], with focus on something in the area, which [move] takes on. */
    fun tab(back: Boolean, move: (FocusDirection) -> Boolean): Boolean {
        val direction = if (back) FocusDirection.Previous else FocusDirection.Next
        val from = focusedPlace() ?: return false
        if (from.isPassed()) {
            left = from
            return leave(from, direction, move)
        }
        val moved = move(direction)
        val to = focusedPlace()
        if (moved && to != null && to !== from && to.isPassed()) returnToPassed()
        return moved
    }

    private fun leave(from: FocusPlaceNode, direction: FocusDirection, move: (FocusDirection) -> Boolean): Boolean {
        if (direction == FocusDirection.Previous) {
            // What stands over the titles in the same list, such as the button that sorts them
            val above = places().takeWhile { it !== from }.lastOrNull { !it.isPassed() }
            if (above != null && above.requestFocus()) return true
        }
        leaving = true
        val edge = if (direction == FocusDirection.Previous) before else after
        edge.requestFocus()
        val moved = move(direction)
        leaving = false
        return moved
    }

    private fun returnToPassed() {
        val target = left?.takeIf { it.isInView() }
            ?: places().firstOrNull { it.kind == FocusPlaceKind.Selected }
            ?: inView().firstOrNull { it.isPassed() }
        target?.requestFocus()
    }

    /** Whether Tab passes this together with the area's others of its kind. */
    private fun FocusPlaceNode.isPassed() =
        (oneStop || kind == FocusPlaceKind.ListItem) && area === this@FocusAreaState

    /** Takes a key that moves by the screen before the scrolled list, which would scroll and leave focus behind. */
    fun onPreviewKey(press: KeyPress): Boolean {
        val move = press.focusMove() as? FocusMove.Page ?: return false
        return isPageContent && focusedPlace() != null && page(move)
    }

    /** Moves a screen on or back, or to an end, and focus with it to what is then where it was. */
    fun page(move: FocusMove.Page): Boolean {
        val node = attached ?: return false
        val scroller = scroller ?: return false
        val from = focusedPlace()?.let { rectOf(it) }
        paging?.cancel()
        paging = node.coroutineScope.launch {
            val before = places()
            when (move) {
                FocusMove.Page.First -> scroller.toStart()
                FocusMove.Page.Last -> scroller.toEnd()
                FocusMove.Page.Up -> scroller.by(-pageHeight())
                FocusMove.Page.Down -> scroller.by(pageHeight())
            }
            // What the scroll brought in has its place only with the next frame, and what it took away is still there,
            // where it was, for one more
            repeat(2) { withFrameNanos {} }
            val shown = inView()
            val target = when {
                move == FocusMove.Page.First -> shown.firstOrNull()
                move == FocusMove.Page.Last -> shown.lastOrNull()
                // At the end already
                before == places() && move == FocusMove.Page.Up -> shown.firstOrNull()
                before == places() && move == FocusMove.Page.Down -> shown.lastOrNull()
                from == null -> shown.firstOrNull()
                else -> shown.minByOrNull { (rectOf(it).center - from.center).getDistanceSquared() }
            }
            target?.requestFocus()
        }
        return true
    }

    /** Scrolls a little way on, or back; false at the end. */
    fun nudge(forward: Boolean): Boolean {
        val node = attached ?: return false
        val scroller = scroller ?: return false
        if (!(if (forward) scroller.state.canScrollForward else scroller.state.canScrollBackward)) return false
        node.coroutineScope.launch { scroller.by(pageHeight() / NUDGES_PER_PAGE * if (forward) 1 else -1) }
        return true
    }

    private fun pageHeight(): Float = view().height * PAGE_FRACTION

    private fun inView(): List<FocusPlaceNode> = places().filter { it.isInView() }

    private fun FocusPlaceNode.isInView(): Boolean {
        if (!isAttached) return false
        val rect = rectOf(this)
        val view = view()
        return rect.top >= view.top - TOLERANCE_PX && rect.bottom <= view.bottom + TOLERANCE_PX &&
            rect.right > view.left && rect.left < view.right
    }

    /** The part of the area no bar covers, in its own coordinates. */
    private fun view(): Rect {
        val node = attached ?: return Rect.Zero
        val size = node.requireLayoutCoordinates().size
        return with(node.requireDensity()) {
            Rect(Offset(0f, topInset.toPx()), Offset(size.width.toFloat(), size.height - bottomInset.toPx()))
        }
    }

    private fun rectOf(place: FocusPlaceNode): Rect {
        val area: LayoutCoordinates = attached?.requireLayoutCoordinates() ?: return Rect.Zero
        return area.localBoundingBoxOf(place.requireLayoutCoordinates(), clipBounds = false)
    }

    /** The title, row or control focus is on, or on a button of. */
    private fun focusedPlace(): FocusPlaceNode? = places().firstOrNull { it.hasFocus }

    /** Everything in the area the keyboard can be put on, top to bottom and then along each line. */
    private fun places(): List<FocusPlaceNode> {
        val node = attached?.takeIf { it.isAttached } ?: return emptyList()
        val found = mutableListOf<FocusPlaceNode>()
        node.traverseDescendants(FocusPlaceKey) {
            if (it is FocusPlaceNode && it.kind != FocusPlaceKind.Field && it.isAttached &&
                it.requireLayoutCoordinates().isAttached
            ) {
                found += it
            }
            // A row's own buttons go with the row
            TraverseDescendantsAction.SkipSubtreeAndContinueTraversal
        }
        val area = node.requireLayoutCoordinates()
        return found
            .map { it to area.localPositionOf(it.requireLayoutCoordinates()) }
            .sortedWith(compareBy({ it.second.y }, { it.second.x }))
            .map { it.first }
    }
}

/** Keeps [FocusAreaState.last] while another page is shown. */
internal val FocusAreaSaver: Saver<FocusAreaState, Any> = listSaver(
    save = { area -> area.last?.let { listOf(it.x, it.y) }.orEmpty() },
    restore = { last -> FocusAreaState(last.takeIf { it.size == 2 }?.let { (x, y) -> Offset(x, y) }) },
)

private data class FocusAreaElement(val area: FocusAreaState) : ModifierNodeElement<FocusAreaNode>() {
    override fun create() = FocusAreaNode(area)

    override fun update(node: FocusAreaNode) {
        node.area.detach(node)
        node.area = area
        area.attach(node)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "focusArea"
    }
}

internal class FocusAreaNode(var area: FocusAreaState) :
    Modifier.Node(),
    TraversableNode {
    override val traverseKey = FocusAreaKey

    override fun onAttach() = area.attach(this)

    override fun onDetach() = area.detach(this)
}

internal object FocusAreaKey

// What was at the edge of a screen stays in view on the next one
private const val PAGE_FRACTION = 0.85f
private const val NUDGES_PER_PAGE = 6

// Rounding puts a control that fills the area a fraction of a pixel past it
private const val TOLERANCE_PX = 1f
