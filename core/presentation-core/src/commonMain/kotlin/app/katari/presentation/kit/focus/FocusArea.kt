package app.katari.presentation.kit.focus

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.pager.LocalScreenOpen
import app.katari.presentation.kit.shortcut.toKeyPress

/**
 * A part of a page the keyboard goes through as one: a list, a grid, a shelf, or a set such as the sidebar's pages.
 * Tab passes its titles and chapters ([FocusPlaceKind.ListItem]) in one press, and coming back returns to the one it
 * left; other controls, such as settings rows, are a stop each, unless the whole set is one ([oneStop]). [scroller]
 * is what Page Up, Page Down, Home and End move; [covered] is the room at its top and bottom that bars cover, which
 * what is focused scrolls clear of. An area inside another, such as a shelf in a list, leaves those keys to it. One
 * [besidePage], such as the sidebar, runs down its side: the arrows go to it sideways only.
 */
@Composable
internal fun FocusArea(
    modifier: Modifier = Modifier,
    scroller: FocusScroller? = null,
    covered: PaddingValues = PaddingValues(0.dp),
    oneStop: Boolean = false,
    besidePage: Boolean = false,
    content: @Composable () -> Unit,
) {
    val root = LocalFocusRoot.current
    val nested = LocalInFocusArea.current
    val area = rememberSaveable(saver = FocusAreaSaver) { FocusAreaState() }
    area.scroller = scroller
    area.topInset = covered.calculateTopPadding()
    area.bottomInset = covered.calculateBottomPadding()
    val intoView = rememberClearOfBars(area.topInset, area.bottomInset)
    area.oneStop = oneStop
    area.isBesidePage = besidePage
    area.isPageContent = scroller != null && !nested
    if (root != null && LocalScreenOpen.current) {
        DisposableEffect(root, area) {
            root.add(area)
            onDispose { root.remove(area) }
        }
    }
    Box(modifier, propagateMinConstraints = true) {
        area.Edge(area.before)
        Box(
            Modifier
                .then(area.node)
                .onFocusChanged { area.hasFocus = it.hasFocus }
                .focusProperties {
                    onEnter = { area.onEnter(this) }
                    onExit = { if (area.held) cancelFocusChange() }
                }
                .onPreviewKeyEvent { it.type == KeyEventType.KeyDown && area.onPreviewKey(it.toKeyPress()) }
                .onKeyEvent { event ->
                    val tab = event.key == Key.Tab && event.type == KeyEventType.KeyDown &&
                        !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed
                    if (!tab || root == null) return@onKeyEvent false
                    root.onKeyboardUsed()
                    area.tab(back = event.isShiftPressed, move = root::moveToControl)
                }
                .focusGroup(),
            propagateMinConstraints = true,
        ) {
            CompositionLocalProvider(
                LocalInFocusArea provides true,
                LocalBringIntoViewSpec provides intoView,
                content = content,
            )
        }
        area.Edge(area.after)
    }
}

/**
 * A set on a page that Tab passes in one press, while the arrow keys move through it, such as a shelf of covers or the
 * chips that pick a group. Coming back to it returns to the one Tab left, or to the current one of the set. The kit's
 * tabs, docks and lists of titles do this by themselves; rows of settings and a form's fields stay a stop each.
 */
@Composable
fun OneTabStop(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FocusArea(modifier = modifier, oneStop = true, content = content)
}

/**
 * Scrolls what is focused into view clear of the bars that cover [top] and [bottom] of the scrolled content. It stays
 * the same object as those change: a new one composes everything in the content again, on every frame a bar slides.
 */
@Composable
internal fun rememberClearOfBars(top: Dp, bottom: Dp): BringIntoViewSpec {
    val spec = remember { ClearOfBars() }
    with(LocalDensity.current) {
        spec.top = top.toPx()
        spec.bottom = bottom.toPx()
    }
    return spec
}

/** Scrolls what is focused into view as Compose does by itself, but clear of the bars over the scrolled content. */
internal class ClearOfBars : BringIntoViewSpec {
    var top by mutableFloatStateOf(0f)
    var bottom by mutableFloatStateOf(0f)

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        super.calculateScrollDistance(offset - top, size, containerSize - top - bottom)
}

/** Where Tab continues from as it leaves the area: just before or after everything in it. */
@Composable
private fun FocusAreaState.Edge(requester: FocusRequester) {
    Box(
        Modifier
            .requiredSize(0.dp)
            .focusRequester(requester)
            .focusProperties { canFocus = leaving }
            .focusTarget(),
    )
}

internal val LocalInFocusArea = staticCompositionLocalOf { false }

/** What Page Up, Page Down, Home and End scroll. */
internal class FocusScroller(
    val state: ScrollableState,
    val toStart: suspend () -> Unit,
    val toEnd: suspend () -> Unit,
) {
    suspend fun by(pixels: Float) {
        state.scrollBy(pixels)
    }
}

@Composable
internal fun rememberFocusScroller(state: LazyListState): FocusScroller = remember(state) {
    FocusScroller(
        state,
        toStart = { state.scrollToItem(0) },
        toEnd = { state.scrollToItem((state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) },
    )
}

@Composable
internal fun rememberFocusScroller(state: LazyGridState): FocusScroller = remember(state) {
    FocusScroller(
        state,
        toStart = { state.scrollToItem(0) },
        toEnd = { state.scrollToItem((state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) },
    )
}

@Composable
internal fun rememberFocusScroller(state: LazyStaggeredGridState): FocusScroller = remember(state) {
    FocusScroller(
        state,
        toStart = { state.scrollToItem(0) },
        toEnd = { state.scrollToItem((state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) },
    )
}

@Composable
internal fun rememberFocusScroller(state: ScrollState): FocusScroller = remember(state) {
    FocusScroller(state, toStart = { state.scrollTo(0) }, toEnd = { state.scrollTo(state.maxValue) })
}
