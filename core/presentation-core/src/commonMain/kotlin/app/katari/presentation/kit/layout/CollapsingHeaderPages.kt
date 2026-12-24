package app.katari.presentation.kit.layout

import androidx.compose.animation.core.animate
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.focus.rememberClearOfBars
import app.katari.presentation.kit.pager.HorizontalPager
import app.katari.presentation.kit.shortcut.KeyboardShortcutScope

/**
 * How far the header of a [CollapsingHeaderPages] has scrolled away. It keeps its place through a window change and
 * when the screen is returned to.
 */
@Stable
class CollapsingHeaderState internal constructor(collapsedPx: Float) {
    /** How much of the header has scrolled out at the top. */
    var collapsedPx by mutableFloatStateOf(collapsedPx)
        private set

    private var rangePx by mutableFloatStateOf(0f)

    /** How much of the header can still scroll out; the open page reaches this far below the window until it has. */
    val remainingPx: Float
        get() = (rangePx - collapsedPx).coerceAtLeast(0f)

    /** Scrolls the header out by [delta], or back in by a negative one, and returns how much of it that took. */
    internal fun scrollBy(delta: Float): Float {
        val before = collapsedPx
        collapsedPx = (before + delta).coerceIn(0f, rangePx)
        return collapsedPx - before
    }

    /** Takes the range its header now has; a header scrolled out all the way stays so when it grows. */
    internal fun resize(range: Float) {
        if (range == rangePx) return
        val wasCollapsed = rangePx > 0f && collapsedPx >= rangePx
        collapsedPx = if (wasCollapsed) range else collapsedPx.coerceAtMost(range)
        rangePx = range
    }

    /** Scrolls the header out, for a page that is being scrolled to a place of its own from code. */
    suspend fun collapse() {
        animate(initialValue = collapsedPx, targetValue = rangePx) { value, _ -> collapsedPx = value }
    }

    internal companion object {
        val Saver = Saver<CollapsingHeaderState, Float>(
            save = { it.collapsedPx },
            restore = { CollapsingHeaderState(it) },
        )
    }
}

/** Keeps how far the header of a [CollapsingHeaderPages] has scrolled away, such as through a rotation. */
@Composable
fun rememberCollapsingHeaderState(): CollapsingHeaderState =
    rememberSaveable(saver = CollapsingHeaderState.Saver) { CollapsingHeaderState(0f) }

/**
 * Pages under one [header] that scrolls away with whichever is open, such as a series' chapters and what it is about
 * under its cover and buttons. The [tabs] naming the pages follow the header up and stay [topPadding] below the top,
 * under the app bar the header runs behind. Each page is a list or column that scrolls on its own and keeps its place
 * while another is open; [pageScroll] is that scroll, so a drag that starts on the header scrolls the page once the
 * header is out. With [userScrollEnabled] a swipe turns the page. What the keyboard moves to scrolls clear of
 * [bottomPadding], the room a dock or a floating button takes over the pages.
 */
@Composable
fun CollapsingHeaderPages(
    state: CollapsingHeaderState,
    pagerState: PagerState,
    pageScroll: (page: Int) -> ScrollableState,
    topPadding: Dp,
    bottomPadding: Dp,
    header: @Composable FramedColumnScope.() -> Unit,
    tabs: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    userScrollEnabled: Boolean = true,
    page: @Composable (page: Int) -> Unit,
) {
    val currentPageScroll by rememberUpdatedState(pageScroll)
    val scroll = remember(state, pagerState) {
        HeaderThenPageScroll(state) { currentPageScroll(pagerState.currentPage) }
    }
    val collapseFirst = remember(state) { CollapseHeaderFirst(state) }
    val sides = LocalContentSides.current
    CompositionLocalProvider(LocalBringIntoViewSpec provides rememberClearOfBars(0.dp, bottomPadding)) {
        Layout(
            contents = listOf(
                {
                    SidesApplied {
                        Column(Modifier.sidesPadding(sides)) {
                            FramedColumnScopeImpl(this, sides.padding).header()
                        }
                    }
                },
                { FramedContent { tabs() } },
                {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = userScrollEnabled,
                        verticalAlignment = Alignment.Top,
                    ) { index ->
                        // The pager composes neighbouring pages ahead of showing them
                        KeyboardShortcutScope(active = index == pagerState.currentPage) {
                            Box(propagateMinConstraints = true) { page(index) }
                        }
                    }
                },
            ),
            modifier = modifier
                .clipToBounds()
                .nestedScroll(collapseFirst)
                // Takes drags that start on the header, and wheel turns a page with nothing left to scroll passes up
                .scrollable(state = scroll, orientation = Orientation.Vertical, reverseDirection = true),
        ) { (headerParts, tabParts, pagerParts), constraints ->
            val loose = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
            val headerPlaceable = headerParts.single().measure(loose)
            val tabsPlaceable = tabParts.single().measure(loose)
            val pinnedAt = topPadding.roundToPx()
            // As tall as with the header out, whatever shows of it: a page measured again on every step of a scroll would
            // compose its rows again each time
            val pagerHeight = (constraints.maxHeight - pinnedAt - tabsPlaceable.height).coerceAtLeast(0)
            val pagerPlaceable = pagerParts.single().measure(Constraints.fixed(constraints.maxWidth, pagerHeight))
            state.resize((headerPlaceable.height - pinnedAt).coerceAtLeast(0).toFloat())
            layout(constraints.maxWidth, constraints.maxHeight) {
                val collapsed = state.collapsedPx.toInt()
                val tabsTop = headerPlaceable.height - collapsed
                // Placed from top to bottom, the order Tab goes in, with the header still drawn over the pages
                headerPlaceable.placeRelativeWithLayer(0, -collapsed, zIndex = 1f)
                tabsPlaceable.placeRelativeWithLayer(0, tabsTop, zIndex = 1f)
                pagerPlaceable.placeRelativeWithLayer(0, tabsTop + tabsPlaceable.height)
            }
        }
    }
}

/** The header and the open page scrolled as one: up, the header goes first; down, it comes back last. */
private class HeaderThenPageScroll(
    private val header: CollapsingHeaderState,
    private val page: () -> ScrollableState,
) : ScrollableState {
    private val delegate = ScrollableState { delta ->
        if (delta > 0f) {
            val byHeader = header.scrollBy(delta)
            byHeader + page().dispatchRawDelta(delta - byHeader)
        } else {
            val byPage = page().dispatchRawDelta(delta)
            byPage + header.scrollBy(delta - byPage)
        }
    }

    override val isScrollInProgress: Boolean
        get() = delegate.isScrollInProgress

    override val canScrollForward: Boolean
        get() = header.remainingPx > 0f || page().canScrollForward

    override val canScrollBackward: Boolean
        get() = header.collapsedPx > 0f || page().canScrollBackward

    override suspend fun scroll(
        scrollPriority: MutatePriority,
        block: suspend ScrollScope.() -> Unit,
    ) = delegate.scroll(scrollPriority, block)

    override fun dispatchRawDelta(delta: Float): Float = delegate.dispatchRawDelta(delta)
}

/** Gives the header a page's scroll up before the page takes any. The scroll down it leaves reaches the header after. */
private class CollapseHeaderFirst(private val header: CollapsingHeaderState) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (available.y < 0f) Offset(0f, -header.scrollBy(-available.y)) else Offset.Zero
}
