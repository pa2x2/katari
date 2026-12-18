package app.katari.entry.interactions.manga.reader.image.strips

import androidx.compose.foundation.lazy.LazyListState

/**
 * How many slots the slot at [index] of a strip is from those on screen, none for one on screen, which its page's
 * decode's turn goes by.
 */
internal fun LazyListState.decodeUrgency(index: Int): Int {
    val visible = layoutInfo.visibleItemsInfo
    if (index < 0 || visible.isEmpty()) return Int.MAX_VALUE
    val first = visible.first().index
    val last = visible.last().index
    return when {
        index < first -> first - index
        index > last -> index - last
        else -> 0
    }
}
