package app.katari.presentation.kit.pager

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.PagerScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.semantics.pageLeft
import androidx.compose.ui.semantics.pageRight
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import app.katari.presentation.kit.content.LocalPagePaper
import app.katari.presentation.kit.content.LocalPagePaperBounds
import app.katari.presentation.kit.layout.pageSpreadSplit
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.rememberMotionScope
import app.katari.presentation.kit.window.currentWindowLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.pager.HorizontalPager as FoundationHorizontalPager

/** The edge a book's pages are bound at, which one page alone turns about: the left for a book read left to right. */
enum class PageBinding {
    Left,
    Right,
}

/**
 * Pages side by side that a reader turns, such as a comic's or a book's paged reading. They slide, as a
 * [HorizontalPager]'s do, until [leaves] turns each over as a leaf of a printed book: a drag lifts the leaf by the edge
 * or corner it holds and lets it fall back or turn over when let go, a mouse pointer resting near an outer corner lifts
 * it, so a click there turns it, and [PageTurnState.turnTo] turns it by itself. One page alone turns about its
 * [binding] edge; with [spread], two pages show and turn about the split between them, where
 * [app.katari.presentation.kit.layout.PageSpread] splits them. A leaf is the part of its page marked with [pageLeaf],
 * such as a comic's picture, or else the page's whole box, laid on the paper the page marks it with or else on the paper
 * the pages are read on. Unlike a [HorizontalPager], it leaves the wheel and keys to the reader, and it keeps the page
 * on each side composed, to show under a lifted leaf. While [userScrollEnabled] is false, as on an e-ink screen, drags
 * neither slide nor lift pages, and only the reader turns them. A page's number belongs in the page, so it slides with
 * it and turns with the leaf it lies on, joining a marked leaf it overlaps through [joinsPageLeaf]; one drawn over the
 * pager stays put while the pages under it move.
 */
@Composable
fun BookPager(
    state: PageTurnState,
    leaves: Boolean,
    binding: PageBinding,
    spread: Boolean,
    modifier: Modifier = Modifier,
    userScrollEnabled: Boolean = true,
    reverseLayout: Boolean = false,
    key: ((index: Int) -> Any)? = null,
    pageContent: @Composable PagerScope.(page: Int) -> Unit,
) {
    val density = LocalDensity.current
    val fold = currentWindowLayout().fold
    // Where the pager lies in the window, to find the fold and the paper round it
    var position by remember { mutableStateOf<Offset?>(null) }
    val paperInWindow = LocalPagePaperBounds.current?.inWindow
    // Taken from where it is placed rather than from a BoxWithConstraints: a pager composed there, in the measure pass
    // after the reader's composition, would look up the reader's new page count with its old keys
    var size by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberMotionScope()
    val showThrough = rememberGraphicsLayer()
    val painter = remember(showThrough) { PageCurlPainter(showThrough) }
    val paper = LocalPagePaper.current.takeOrElse { KatariTheme.colors.background }
    val keyOf: (Int) -> Any = key ?: { it }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pagerBounds = Rect(Offset.Zero, size.toSize())
    val paperBounds = position?.let { at -> paperInWindow?.translate(-at) }?.let { paper ->
        Rect(
            minOf(paper.left, 0f),
            minOf(paper.top, 0f),
            maxOf(paper.right, pagerBounds.right),
            maxOf(paper.bottom, pagerBounds.bottom),
        )
    } ?: pagerBounds
    if (leaves && size != IntSize.Zero) {
        val spine = when {
            spread -> with(density) {
                val split = pageSpreadSplit(size.width.toDp(), position?.x?.toDp(), fold)
                ((split.leftWidth + split.rightStart) / 2).toPx()
            }
            binding == PageBinding.Left -> paperBounds.left
            else -> paperBounds.right
        }
        val layout = LeafLayout(
            width = pagerBounds.width,
            height = pagerBounds.height,
            paper = paperBounds,
            spine = spine,
            spread = spread,
            leafSide = if (binding == PageBinding.Left) 1 else -1,
            reverseLayout = reverseLayout,
            key = keyOf,
            leaves = { page -> state.pages[page]?.markedLeaves().orEmpty() },
            throwVelocity = with(density) { THROW_SPEED.toPx() },
            cornerReach = with(density) { CORNER_REACH.toPx() },
            lift = with(density) { Offset(CORNER_LIFT_ACROSS.toPx(), CORNER_LIFT_DOWN.toPx()) },
        )
        SideEffect { state.layout = layout }
    }
    val turning = if (leaves) {
        val drags = if (userScrollEnabled) {
            Modifier
                .pointerInput(state) { liftedCorners(state, scope) }
                .pointerInput(state) { leafDrags(state, scope) }
                .leafTurnActions(state, reverseLayout, rtl, scope)
        } else {
            Modifier
        }
        // The leaf turns over the paper round the pager too, so only the pages are kept to the pager
        drags.drawWithContent {
            clipRect { this@drawWithContent.drawContent() }
            val pose = state.shown ?: return@drawWithContent
            clipRect(paperBounds.left, paperBounds.top, paperBounds.right, paperBounds.bottom) {
                with(painter) { drawLeaf(pose, { page -> state.pages[page]?.layer }, paper) }
            }
        }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .onPlaced {
                position = it.positionInWindow()
                size = it.size
            }
            .then(turning),
        propagateMinConstraints = true,
    ) {
        FoundationHorizontalPager(
            state = state.pager,
            userScrollEnabled = userScrollEnabled && !leaves,
            beyondViewportPageCount = 1,
            reverseLayout = reverseLayout,
            key = key,
        ) { page ->
            RecordedPage(state, keyOf(page), recording = leaves) { pageContent(page) }
        }
    }
}

/**
 * The page actions accessibility services offer, which the pager drops along with its own drags: paging left or right,
 * or scrolling, which pages, turns a leaf toward that side. Leaves lie on screen in the book's order whatever the
 * layout direction, so a service's left and right are the screen's.
 */
private fun Modifier.leafTurnActions(
    state: PageTurnState,
    reverseLayout: Boolean,
    rtl: Boolean,
    scope: CoroutineScope,
) =
    semantics {
        val pager = state.pager
        fun turnToward(toward: Int): Boolean {
            val page = pager.currentPage + if (reverseLayout) -toward else toward
            if (page !in 0 until pager.pageCount) return false
            scope.launch { state.turnTo(page) }
            return true
        }
        // Counted from the left. A service takes the range to count toward the end of the layout direction unless
        // reversed, and flips scrolls left and right under a right-to-left one, so reversing it there keeps them on
        // the screen's sides; scrolling forward goes toward the end, which is the left there
        horizontalScrollAxisRange = ScrollAxisRange(
            value = {
                (if (reverseLayout) pager.pageCount - 1 - pager.currentPage else pager.currentPage).toFloat()
            },
            maxValue = { (pager.pageCount - 1).coerceAtLeast(0).toFloat() },
            reverseScrolling = rtl,
        )
        scrollBy { x, _ ->
            when {
                x > 0f -> turnToward(1)
                x < 0f -> turnToward(-1)
                else -> false
            }
        }
        pageLeft { turnToward(-1) }
        pageRight { turnToward(1) }
    }

// A leaf let go faster than this, in dp a second, goes the way it was thrown
private val THROW_SPEED = 450.dp

private val CORNER_REACH = 44.dp
private val CORNER_LIFT_ACROSS = 30.dp
private val CORNER_LIFT_DOWN = 24.dp
