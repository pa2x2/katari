package app.katari.presentation.kit.pager

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import app.katari.presentation.kit.content.LocalContentInView
import app.katari.presentation.kit.focus.LocalFocusRoot
import app.katari.presentation.kit.navigation.DockPlacement
import app.katari.presentation.kit.navigation.DockedPage
import app.katari.presentation.kit.navigation.LocalDockHideRequests
import app.katari.presentation.kit.shortcut.KeyboardShortcutScope
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import androidx.compose.foundation.pager.HorizontalPager as FoundationHorizontalPager

/**
 * Whether the screen around is the open one of its [ScreenPager]; the others are built too. What a screen has beyond
 * its own place goes by this: its sheets, dialogs and menus, which are windows above every screen, the window's title,
 * the messages it shows for the app, and being where the keyboard goes on.
 */
internal val LocalScreenOpen = compositionLocalOf { true }

/** What a screen of a [ScreenPager] is to the person. */
enum class ScreenPresence {
    /** The one they are on. */
    Open,

    /** Next to the open one or coming into view, so it has to be up to date. */
    Beside,

    /** Built and nothing more, for going back to it. */
    Away,
}

/**
 * Whole screens side by side, such as the home tabs over their dock: [selected] is the open one, and with [swipeable]
 * a sideways swipe goes to the one beside it, one screen a swipe, by touch or a touchpad. [onSwipedTo] is told where a
 * swipe came to rest, for the caller to select. Selecting one otherwise, such as by a tap on the dock, fades it in.
 * For pages inside one screen use [HorizontalPager]; one that sets `handsSwipesOn` passes a swipe past its last page on
 * to the next screen.
 *
 * Swiping pauses while the dock makes way, as for a selection or content that fills the window. So that a swipe moves
 * smoothly from its first frame, a swipeable pager keeps the screens gone to built, and builds the ones beside the open
 * one while nothing else goes on. Those out of view are cut off: their keyboard shortcuts don't run, they hide no dock
 * and show no sheets, dialogs or menus, what moves without end in them holds still, and a screen reader doesn't see them. What else a screen does only while
 * open goes by the [ScreenPresence] that [content] is given.
 */
@Composable
fun <T : Any> ScreenPager(
    state: ScreenPagerState<T>,
    selected: T,
    onSwipedTo: (screen: T) -> Unit,
    swipeable: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (screen: T, presence: ScreenPresence) -> Unit,
) {
    val pager = state.pager
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSwipedTo by rememberUpdatedState(onSwipedTo)
    LaunchedEffect(state) { snapshotFlow { currentSelected }.collectLatest(state::goTo) }
    LaunchedEffect(state) { state.followSwipes { if (it != currentSelected) currentOnSwipedTo(it) } }
    LaunchedEffect(state, swipeable) { if (swipeable) state.prepareNeighbours() else state.forgetScreens() }

    val dockHidden = LocalDockHideRequests.current?.hides(DockPlacement.Bottom) == true
    val swiping by rememberUpdatedState(swipeable && !dockHidden && state.goingTo == null)
    val layoutDirection = LocalLayoutDirection.current
    val fling = PagerDefaults.flingBehavior(pager)
    val scope = rememberCoroutineScope()
    val swipe = remember(pager, fling, scope, layoutDirection) {
        ScreenSwipe(
            pager = pager,
            fling = fling,
            scope = scope,
            forwardSign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f,
            enabled = { swiping },
        )
    }
    val scrolls = remember(state) { ScreenScrolls(state) }
    val overscroll = rememberOverscrollEffect()
    CompositionLocalProvider(LocalScreenSwipe provides swipe) {
        FoundationHorizontalPager(
            state = pager,
            modifier = modifier
                .graphicsLayer { alpha = state.visibility.value }
                .pointerInput(state) {
                    awaitPointerEventScope {
                        while (true) {
                            val _ = awaitPointerEvent(PointerEventPass.Initial)
                            state.onActivity()
                        }
                    }
                }
                .overscroll(overscroll)
                .scrollable(
                    state = swipe.scrollable,
                    orientation = Orientation.Horizontal,
                    overscrollEffect = overscroll,
                    enabled = swiping,
                    reverseDirection = ScrollableDefaults.reverseDirection(
                        layoutDirection = layoutDirection,
                        orientation = Orientation.Horizontal,
                        reverseScrolling = false,
                    ),
                    flingBehavior = fling,
                ),
            userScrollEnabled = false,
            overscrollEffect = null,
            beyondViewportPageCount = pager.pageCount,
            key = { state.screens[it] },
            // The pager's own moves it by what scrolls inside a page, even with its scrolling off
            pageNestedScrollConnection = NoNestedScroll,
        ) { index ->
            val screen = state.screens[index]
            val inView by remember(state, screen) { derivedStateOf { state.isInView(screen) } }
            LaunchedEffect(inView, swipeable) { if (inView && swipeable) state.keep(screen) }
            val built by remember(state, screen) { derivedStateOf { state.isBuilt(screen) } }
            ScreenPage(pager, swipe, scrolls, index, open = screen == selected, inView = inView) {
                if (built) {
                    val presence = when {
                        screen == selected -> ScreenPresence.Open
                        inView || abs(index - state.screens.indexOf(selected)) == 1 -> ScreenPresence.Beside
                        else -> ScreenPresence.Away
                    }
                    content(screen, presence)
                }
            }
        }
    }
}

@Composable
private fun ScreenPage(
    pager: PagerState,
    swipe: ScreenSwipe,
    scrolls: NestedScrollConnection,
    index: Int,
    open: Boolean,
    inView: Boolean,
    content: @Composable () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val focusRoot = LocalFocusRoot.current
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        // A screen left goes on existing, and would keep the keys, and the on-screen keyboard open
        if (!open && hasFocus) focusRoot?.leave() ?: focusManager.clearFocus()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onFocusChanged { hasFocus = it.hasFocus }
            .focusProperties { onEnter = { if (index != pager.currentPage) cancelFocusChange() } }
            .focusGroup()
            .pageWheel(swipe.turns, Orientation.Horizontal, LocalLayoutDirection.current, swipe::turn)
            .nestedScroll(scrolls)
            .then(KeepsIntoViewRequests)
            .then(if (inView) Modifier else Modifier.clearAndSetSemantics {}),
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalContentInView provides inView, LocalScreenOpen provides open) {
            KeyboardShortcutScope(active = open) { DockedPage(open = open, content = content) }
        }
    }
}

private object NoNestedScroll : NestedScrollConnection

/** Keeps the fling a row has no room left for from moving the screens, and tells [state] of any scrolling. */
private class ScreenScrolls(private val state: ScreenPagerState<*>) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        state.onActivity()
        return Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = Velocity(available.x, 0f)
}

/** Ends requests to scroll something in a screen into view there, which would otherwise scroll the screens too. */
private data object KeepsIntoViewRequests : ModifierNodeElement<KeepsIntoViewRequestsNode>() {
    override fun create() = KeepsIntoViewRequestsNode()

    override fun update(node: KeepsIntoViewRequestsNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "keepsIntoViewRequests"
    }
}

private class KeepsIntoViewRequestsNode :
    Modifier.Node(),
    BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) = Unit
}
