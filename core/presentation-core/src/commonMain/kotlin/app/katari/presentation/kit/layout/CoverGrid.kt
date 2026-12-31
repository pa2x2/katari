package app.katari.presentation.kit.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.focus.FocusArea
import app.katari.presentation.kit.focus.rememberFocusScroller
import app.katari.presentation.kit.layout.scroll.FastScrollLazyVerticalGrid
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A scrolling grid of entries, such as a library page, a catalog or a feed, instead of a `LazyVerticalGrid`. Its
 * columns are the [columns] of [coverGridCells], [coverListCells] or [RowGridColumn]. It keeps clear of the screen's
 * side room itself, so [contentPadding] only adds to it, such as the room under the app bar. A window worked with a
 * mouse shows a scrollbar at its end edge; [fastScroll] gives a touch window a draggable thumb for long grids.
 * [content] is given how many columns the grid lays out, for items that size themselves by it, such as a preview that
 * fills whole lines. With [sizing], whose size its [coverGridCells] follow, the person resizes the covers on the grid
 * itself and the grid reports its column count. The title at its top stays there when the columns change.
 */
@Composable
fun CoverGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    fastScroll: Boolean = false,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    sizing: CoverSizing? = null,
    content: LazyGridScope.(columnCount: Int) -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val sides = LocalContentSides.current
    val padding = contentPadding.plusSides(sides, direction)
    val resizing = if (sizing != null) modifier.coverResizing(sizing) else modifier
    BoxWithConstraints(modifier = resizing, propagateMinConstraints = true) {
        val width = maxWidth - padding.calculateStartPadding(direction) - padding.calculateEndPadding(direction)
        val columnCount = columns.columnCount(width, horizontalArrangement.spacing)
        if (sizing != null) SideEffect { sizing.columns = if (columns == ShelfCells) 0 else columnCount }
        KeepPlace(state, columnCount, width)
        val gridContent: LazyGridScope.() -> Unit = { content(columnCount) }
        SidesApplied {
            FocusArea(scroller = rememberFocusScroller(state), covered = padding) {
                Grid(
                    columns = columns,
                    state = state,
                    padding = padding,
                    fastScroll = fastScroll,
                    thumbEndPadding = sides.insetEnd,
                    verticalArrangement = verticalArrangement,
                    horizontalArrangement = horizontalArrangement,
                    content = gridContent,
                )
            }
        }
        if (sizing != null) {
            // Over the grid as tall as it is, so a grid of a few covers still takes only their height
            Box(contentAlignment = Alignment.BottomCenter, modifier = Modifier.matchParentSize()) {
                CoverSizePill(
                    sizing = sizing,
                    modifier = Modifier.padding(bottom = padding.calculateBottomPadding() + KatariTheme.spacing.l),
                )
            }
        }
    }
}

@Composable
private fun Grid(
    columns: GridCells,
    state: LazyGridState,
    padding: PaddingValues,
    fastScroll: Boolean,
    thumbEndPadding: Dp,
    verticalArrangement: Arrangement.Vertical,
    horizontalArrangement: Arrangement.Horizontal,
    content: LazyGridScope.() -> Unit,
) {
    if (fastScroll) {
        FastScrollLazyVerticalGrid(
            columns = columns,
            state = state,
            contentPadding = padding,
            endContentPadding = thumbEndPadding,
            verticalArrangement = verticalArrangement,
            horizontalArrangement = horizontalArrangement,
            content = content,
        )
    } else {
        ScrollbarFrame(state = state, contentPadding = padding) {
            LazyVerticalGrid(
                columns = columns,
                state = state,
                contentPadding = padding,
                verticalArrangement = verticalArrangement,
                horizontalArrangement = horizontalArrangement,
                content = content,
            )
        }
    }
}
