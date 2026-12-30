package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import eu.kanade.tachiyomi.ui.browse.feed.timeline.FeedRow

/**
 * Keeps the feed item the reader is looking at in place when items are inserted above it: by a refresh, or by a gap
 * loading above the viewport.
 *
 * Lazy lists, grids and pagers follow their first visible item by key only while it stays within a window of nearby
 * indices (about 130 items for lists and pagers, 290 for grids). A refresh that inserts more items than that would
 * leave the viewport at the old index, showing other items instead. The position is requested after composition but
 * before the next measure, while the layout still describes the previous rows, so the old index is never drawn
 * against the new ones and a scroll in progress cannot override it.
 *
 * An item the listing moved up among the [arrivalRowCount] rows that just arrived would take the reader along, past
 * what they hadn't seen, so the next item that stayed takes its place on screen, unless [followsMovedItem].
 *
 * [firstVisibleItem] receives which indices of the measured rows are items to go by (gap and divider rows move with the
 * items around them, so they make poor anchors) and returns the index of the first visible one together with the
 * scroll offset that keeps it where it is.
 */
@Composable
internal fun KeepFeedPositionAcrossPrepends(
    rows: List<FeedRow>,
    arrivalRowCount: Int,
    viewportKey: Any?,
    firstVisibleItem: (isItem: (index: Int) -> Boolean) -> Pair<Int, Int>?,
    requestScrollToItem: (index: Int, scrollOffset: Int) -> Unit,
    followsMovedItem: Boolean = false,
) {
    val measured = remember(viewportKey) { MeasuredFeedRows() }

    SideEffect {
        val previousRows = measured.rows
        val previousArrivalRowCount = measured.arrivalRowCount
        measured.rows = rows
        measured.arrivalRowCount = arrivalRowCount
        if (previousRows == null || previousRows === rows) return@SideEffect

        fun newIndexOf(index: Int): Int = rows.indexOfFirst { it.key == previousRows[index].key }
        fun isItem(index: Int): Boolean = previousRows.getOrNull(index) is FeedRow.Item
        fun movedUp(index: Int): Boolean = index >= previousArrivalRowCount && newIndexOf(index) in 0..<arrivalRowCount

        val first = firstVisibleItem(::isItem) ?: return@SideEffect
        val stayed = if (!followsMovedItem && movedUp(first.first)) {
            firstVisibleItem { isItem(it) && !movedUp(it) }?.copy(second = first.second)
        } else {
            null
        }
        val (index, scrollOffset) = stayed ?: first
        val newIndex = newIndexOf(index).takeIf { it >= 0 } ?: return@SideEffect
        // Left alone, the layout follows its first item by key, so another item has to be asked for wherever it is
        if (newIndex != index || stayed != null) {
            requestScrollToItem(newIndex, scrollOffset)
        }
    }
}

internal fun LazyListState.firstVisibleFeedItem(isItem: (index: Int) -> Boolean): Pair<Int, Int>? {
    val visibleItems = layoutInfo.visibleItemsInfo
    val first = visibleItems.firstOrNull { it.index == firstVisibleItemIndex } ?: return null
    val item = visibleItems.firstOrNull { isItem(it.index) } ?: return null
    return item.index to firstVisibleItemScrollOffset + first.offset - item.offset
}

internal fun LazyGridState.firstVisibleFeedItem(isItem: (index: Int) -> Boolean): Pair<Int, Int>? {
    val visibleItems = layoutInfo.visibleItemsInfo
    val first = visibleItems.firstOrNull { it.index == firstVisibleItemIndex } ?: return null
    val item = visibleItems.firstOrNull { isItem(it.index) } ?: return null
    return item.index to firstVisibleItemScrollOffset + first.offset.y - item.offset.y
}

private class MeasuredFeedRows {
    var rows: List<FeedRow>? = null
    var arrivalRowCount = 0
}
