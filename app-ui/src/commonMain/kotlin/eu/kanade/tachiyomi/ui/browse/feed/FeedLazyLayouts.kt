package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.katari.entry.ui.grid.CommonEntryItemDefaults
import app.katari.presentation.kit.layout.CoverGrid
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ShelfBooks
import app.katari.presentation.kit.layout.ShelfGrid
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.ui.browse.feed.timeline.FeedRow

/**
 * A feed's rows one per line, with [footer] after them when [showFooter]. Each run of entries between gap and divider
 * rows is one row group card.
 */
@Composable
internal fun FeedLazyList(
    rows: List<FeedRow>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    showFooter: Boolean,
    rowContent: @Composable (FeedRow) -> Unit,
    footer: @Composable () -> Unit,
) {
    val positions = remember(rows) { RowGroupPosition.ofRuns(rows) { it is FeedRow.Item } }
    RowList(
        state = listState,
        contentPadding = contentPadding + PaddingValues(vertical = KatariTheme.spacing.s),
    ) {
        itemsIndexed(
            items = rows,
            key = { _, row -> row.key },
            contentType = { _, row -> row.contentType() },
        ) { index, row ->
            val position = positions[index]
            if (position != null) {
                RowGroupItem(position = position) { rowContent(row) }
            } else {
                rowContent(row)
            }
        }
        if (showFooter) {
            item(key = FOOTER_KEY) { footer() }
        }
    }
}

/**
 * A feed's rows in a grid. Gap and divider rows take a whole line, so the line before one ends early: a seen item
 * never shares a line with new ones.
 */
@Composable
internal fun FeedLazyGrid(
    rows: List<FeedRow>,
    columns: GridCells,
    sizing: CoverSizing?,
    gridState: LazyGridState,
    contentPadding: PaddingValues,
    showFooter: Boolean,
    rowContent: @Composable (FeedRow) -> Unit,
    footer: @Composable () -> Unit,
) {
    CoverGrid(
        columns = columns,
        state = gridState,
        contentPadding = contentPadding + PaddingValues(KatariTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(CommonEntryItemDefaults.GridVerticalSpacer),
        horizontalArrangement = Arrangement.spacedBy(CommonEntryItemDefaults.GridHorizontalSpacer),
        sizing = sizing,
    ) {
        feedRows(rows, itemContentType = FeedRow.Item::class, showFooter, rowContent, footer)
    }
}

/** A feed's rows as books on shelves, whose gap and divider rows take a whole line as in [FeedLazyGrid]. */
@Composable
internal fun FeedLazyShelf(
    rows: List<FeedRow>,
    sizing: CoverSizing,
    gridState: LazyGridState,
    contentPadding: PaddingValues,
    showFooter: Boolean,
    rowContent: @Composable (FeedRow) -> Unit,
    footer: @Composable () -> Unit,
) {
    ShelfGrid(
        sizing = sizing,
        state = gridState,
        contentPadding = contentPadding + PaddingValues(KatariTheme.spacing.s),
    ) {
        feedRows(rows, itemContentType = ShelfBooks, showFooter, rowContent, footer)
    }
}

private fun LazyGridScope.feedRows(
    rows: List<FeedRow>,
    itemContentType: Any,
    showFooter: Boolean,
    rowContent: @Composable (FeedRow) -> Unit,
    footer: @Composable () -> Unit,
) {
    items(
        items = rows,
        key = FeedRow::key,
        span = { row -> if (row is FeedRow.Item) GridItemSpan(1) else GridItemSpan(maxLineSpan) },
        contentType = { row -> if (row is FeedRow.Item) itemContentType else row.contentType() },
    ) { row ->
        rowContent(row)
    }
    if (showFooter) {
        item(key = FOOTER_KEY, span = { GridItemSpan(maxLineSpan) }) { footer() }
    }
}

private fun FeedRow.contentType(): Int {
    return when (this) {
        is FeedRow.Item -> 0
        is FeedRow.Gap -> 1
        FeedRow.SeenDivider -> 2
    }
}

private const val FOOTER_KEY = "feed-footer"
