package app.katari.presentation.kit.pager

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import androidx.compose.foundation.pager.HorizontalPager as FoundationHorizontalPager
import androidx.compose.foundation.pager.VerticalPager as FoundationVerticalPager

/**
 * Pages side by side, swiped through by touch or turned one at a time by a wheel or a touchpad swipe (see [pageWheel]).
 * [userScrollEnabled] covers both.
 *
 * [onUserTurn] is told the page a person's drag, wheel or touchpad swipe left the pager on, but not a page [state] was
 * moved to from code, so a screen that keeps the selected page itself, such as Browse's feed switcher, can tell a turn
 * it has to follow from one it made.
 *
 * With [handsSwipesOn], in a screen of a [ScreenPager], a swipe that starts on the first or last page goes on to the
 * screen beside. For the pager a screen is made of, not for a smaller one that a swipe past its end should leave alone.
 */
@Composable
fun HorizontalPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    userScrollEnabled: Boolean = true,
    beyondViewportPageCount: Int = PagerDefaults.BeyondViewportPageCount,
    pageSpacing: Dp = 0.dp,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    key: ((index: Int) -> Any)? = null,
    overscrollEffect: OverscrollEffect? = rememberOverscrollEffect(),
    onUserTurn: ((page: Int) -> Unit)? = null,
    handsSwipesOn: Boolean = false,
    pageContent: @Composable PagerScope.(page: Int) -> Unit,
) {
    val screenSwipe = LocalScreenSwipe.current
    val ownTurns = remember(state) { WheelTurns() }
    val turns = screenSwipe?.turns ?: ownTurns
    val currentOnUserTurn by rememberUpdatedState(onUserTurn)
    val turn = rememberPageTurn(
        state = state,
        onTurned = { currentOnUserTurn?.invoke(it) },
        onPastEnd = { handsSwipesOn && screenSwipe?.turn(it) == true },
    )
    if (onUserTurn != null) ReportDraggedTurns(state, onUserTurn)
    FoundationHorizontalPager(
        state = state,
        modifier = if (handsSwipesOn && userScrollEnabled && screenSwipe != null) {
            modifier.handsSwipesOn(state, screenSwipe)
        } else {
            modifier
        },
        pageSpacing = pageSpacing,
        userScrollEnabled = userScrollEnabled,
        beyondViewportPageCount = beyondViewportPageCount,
        verticalAlignment = verticalAlignment,
        key = key,
        overscrollEffect = overscrollEffect,
    ) { page ->
        WheelTurnedPage(
            state = state,
            page = page,
            turns = turns,
            orientation = Orientation.Horizontal,
            enabled = userScrollEnabled,
            turn = turn,
        ) {
            pageContent(page)
        }
    }
}

/**
 * Pages one above another, swiped through by touch or turned one at a time by a wheel or a touchpad swipe (see
 * [pageWheel]). [userScrollEnabled] covers both.
 */
@Composable
fun VerticalPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    userScrollEnabled: Boolean = true,
    beyondViewportPageCount: Int = PagerDefaults.BeyondViewportPageCount,
    key: ((index: Int) -> Any)? = null,
    pageContent: @Composable PagerScope.(page: Int) -> Unit,
) {
    val turns = remember(state) { WheelTurns() }
    val turn = rememberPageTurn(state, onTurned = {}, onPastEnd = { false })
    FoundationVerticalPager(
        state = state,
        modifier = modifier,
        userScrollEnabled = userScrollEnabled,
        beyondViewportPageCount = beyondViewportPageCount,
        key = key,
    ) { page ->
        WheelTurnedPage(
            state = state,
            page = page,
            turns = turns,
            orientation = Orientation.Vertical,
            enabled = userScrollEnabled,
            turn = turn,
        ) {
            pageContent(page)
        }
    }
}

/**
 * What a wheel or touchpad turns [state]'s pages with. [onTurned] is told the page a turn reached once it has slid all
 * the way in; a turn cut short by another turn or a drag is not, as that one reports its own page. [onPastEnd] gets a
 * turn past the first or last page, and returns whether anything came of it.
 */
@Composable
private fun rememberPageTurn(
    state: PagerState,
    onTurned: (page: Int) -> Unit,
    onPastEnd: (pages: Int) -> Boolean,
): (pages: Int) -> Boolean {
    val scope = rememberCoroutineScope()
    val currentOnTurned by rememberUpdatedState(onTurned)
    val currentOnPastEnd by rememberUpdatedState(onPastEnd)
    return remember(state, scope) {
        { pages ->
            val target = state.turnTarget(pages)
            if (target in 0 until state.pageCount) {
                scope.launch {
                    state.animateScrollToPage(target)
                    currentOnTurned(target)
                }
                true
            } else {
                currentOnPastEnd(pages)
            }
        }
    }
}

@Composable
private fun PagerScope.WheelTurnedPage(
    state: PagerState,
    page: Int,
    turns: WheelTurns,
    orientation: Orientation,
    enabled: Boolean,
    turn: (pages: Int) -> Boolean,
    content: @Composable PagerScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            // The arrow keys and Tab pass the pages beside the one shown, which are laid out ahead of being turned to
            .focusProperties { onEnter = { if (page != state.currentPage) cancelFocusChange() } }
            .focusGroup()
            .then(
                if (enabled) {
                    Modifier.pageWheel(turns, orientation, LocalLayoutDirection.current, turn)
                } else {
                    Modifier
                },
            ),
        propagateMinConstraints = true,
    ) {
        content()
    }
}

/**
 * Hands [onTurn] the page a drag left the pager on once it comes to rest. The pager also comes to rest after being
 * moved from code or clamped to fewer pages, so only a rest that follows a drag counts.
 */
@Composable
private fun ReportDraggedTurns(state: PagerState, onTurn: (page: Int) -> Unit) {
    val currentOnTurn by rememberUpdatedState(onTurn)
    LaunchedEffect(state) {
        var dragged = false
        launch {
            state.interactionSource.interactions.collect {
                if (it is DragInteraction.Start) dragged = true
            }
        }
        snapshotFlow { state.isScrollInProgress }
            .filter { !it }
            .collect {
                if (!dragged) return@collect
                dragged = false
                currentOnTurn(state.currentPage)
            }
    }
}
