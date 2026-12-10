package app.katari.presentation.kit.pager

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.PagerScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.LocalPagePaper
import app.katari.presentation.kit.layout.pageSpreadSplit
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.rememberMotionScope
import app.katari.presentation.kit.window.currentWindowLayout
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
 * [app.katari.presentation.kit.layout.PageSpread] splits them. A leaf is the page's whole box, laid on the paper the
 * pages are read on. Unlike a [HorizontalPager], it leaves the wheel and keys to the reader, and it keeps the page on
 * each side composed, to show under a lifted leaf. While [userScrollEnabled] is false, as on an e-ink screen, drags
 * neither slide nor lift pages, and only the reader turns them.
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
    // Where the pager starts in the window, to find the fold within it
    var left by remember { mutableStateOf<Dp?>(null) }
    // Taken from where it is placed rather than from a BoxWithConstraints: a pager composed there, in the measure pass
    // after the reader's composition, would look up the reader's new page count with its old keys
    var size by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberMotionScope()
    val painter = remember { PageCurlPainter() }
    val paper = LocalPagePaper.current.takeOrElse { KatariTheme.colors.background }
    val keyOf: (Int) -> Any = key ?: { it }
    if (leaves && size != IntSize.Zero) {
        val width = size.width.toFloat()
        val spine = when {
            spread -> with(density) {
                val split = pageSpreadSplit(size.width.toDp(), left, fold)
                ((split.leftWidth + split.rightStart) / 2).toPx()
            }
            binding == PageBinding.Left -> 0f
            else -> width
        }
        val layout = LeafLayout(
            width = width,
            height = size.height.toFloat(),
            spine = spine,
            spread = spread,
            leafSide = if (binding == PageBinding.Left) 1 else -1,
            reverseLayout = reverseLayout,
            key = keyOf,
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
        } else {
            Modifier
        }
        Modifier
            .clipToBounds()
            .then(drags)
            .drawWithContent {
                drawContent()
                val pose = state.shown ?: return@drawWithContent
                with(painter) { drawLeaf(pose, state.layers::get, paper) }
            }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .onPlaced {
                left = with(density) { it.positionInWindow().x.toDp() }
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
            if (leaves) {
                RecordedPage(state, keyOf(page)) { pageContent(page) }
            } else {
                pageContent(page)
            }
        }
    }
}

/**
 * A page that records what it draws for a leaf to show, and draws nothing itself while a leaf is up, which then shows
 * it.
 */
@Composable
private fun RecordedPage(state: PageTurnState, key: Any, content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    DisposableEffect(state, key, layer) {
        state.layers[key] = layer
        onDispose { if (state.layers[key] === layer) state.layers.remove(key) }
    }
    Box(
        modifier = Modifier.drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            if (!state.covers) drawLayer(layer)
        },
        propagateMinConstraints = true,
    ) {
        content()
    }
}

// A leaf let go faster than this, in dp a second, goes the way it was thrown
private val THROW_SPEED = 450.dp

private val CORNER_REACH = 44.dp
private val CORNER_LIFT_ACROSS = 30.dp
private val CORNER_LIFT_DOWN = 24.dp
