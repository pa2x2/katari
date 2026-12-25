package app.katari.presentation.kit.layout

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.focus.FocusArea
import app.katari.presentation.kit.focus.rememberFocusScroller
import kotlin.math.ceil
import kotlin.math.min

/**
 * Cards flowing down the screen in columns, such as global search's source cards or the statistics dashboard. A card
 * stays between [CardMinWidth] and [CardMaxWidth] wide, so a wider window adds columns rather than stretching cards; a
 * window too narrow for two columns has one card across its width. A card goes into the shortest column, so cards of
 * different heights leave no gaps; one that needs the width, such as a wide chart, spans every column with
 * `StaggeredGridItemSpan.FullLine`. The flow keeps clear of the screen's side room itself, so [contentPadding] only adds
 * to it, and adds no space of its own: row group and dashboard cards already keep their side margin and the gap below
 * them, so one column looks as it does in a [RowList].
 *
 * [maxColumns] caps the columns for content whose sections are too short to fill them; the cards then widen to share
 * the width, past [CardMaxWidth].
 *
 * [firstItemKey] is the key of the content's first item. A flow still at its top stays there when that changes, such as
 * when a search source that answers sorts above the one shown first, or a banner loads in above a dashboard's cards.
 * Lazy layouts follow their first visible item by key, so without this the flow would slide down after the old first
 * item and leave the new one above the screen, where nothing tells the reader it is. A flow scrolled away from its top
 * keeps following what the reader is looking at.
 */
@Composable
fun CardFlow(
    firstItemKey: Any?,
    modifier: Modifier = Modifier,
    state: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    maxColumns: Int? = null,
    content: LazyStaggeredGridScope.() -> Unit,
) {
    KeepAtTop(firstItemKey, state)
    val direction = LocalLayoutDirection.current
    val padding = contentPadding.plusSides(LocalContentSides.current, direction)
    BoxWithConstraints(modifier = modifier) {
        val width = maxWidth - padding.calculateStartPadding(direction) - padding.calculateEndPadding(direction)
        val fitted = min((width / CardMinWidth).toInt(), ceil(width / CardMaxWidth).toInt())
        val columns = min(fitted, maxColumns ?: fitted).coerceAtLeast(1)
        SidesApplied {
            FocusArea(scroller = rememberFocusScroller(state), covered = padding) {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(columns),
                    state = state,
                    contentPadding = padding,
                    content = content,
                )
            }
        }
    }
}

/**
 * Requests the top after composition but before the next measure, while [state] still describes the previous order.
 * Takes the first item's key rather than the items: a reorder keeps the same set of items, which Compose would take as
 * unchanged and skip this.
 */
@Composable
private fun KeepAtTop(firstItemKey: Any?, state: LazyStaggeredGridState) {
    val shown = remember { ShownFirstItem() }
    SideEffect {
        val previousKey = shown.key
        shown.key = firstItemKey
        if (previousKey == null || previousKey == firstItemKey) return@SideEffect
        if (state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0) {
            state.requestScrollToItem(0)
        }
    }
}

private class ShownFirstItem {
    var key: Any? = null
}

private val CardMinWidth = 320.dp
private val CardMaxWidth = 480.dp
