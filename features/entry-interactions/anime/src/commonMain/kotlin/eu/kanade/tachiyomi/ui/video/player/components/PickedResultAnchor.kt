package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.snapshotFlow

/**
 * Keeps a result the viewer picked where it is on the online subtitles page while the added group opens or grows
 * above it. The list holds its first row still, so on a page scrolled to its top the picked result would move down,
 * out of sight with the Adjust timing it then shows.
 *
 * The page tells [place] how many rows are above the results each time it composes. The held row's place is requested
 * before the list lays new rows out, in the same pass: scrolling once they are laid out is too late, as the rows they
 * pushed down have already started sliding there and draw over the rows above them while they do.
 */
@Stable
internal class PickedResultAnchor(private val list: LazyListState) {
    private var held: Held? = null
    private var rowsAbove = 0

    /** Holds the row of [key] where it is now, until rows open above it or the viewer scrolls. */
    fun hold(key: Any) {
        held = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.let { Held(it.index, it.offset) }
    }

    /** Puts the held row back where it was when the [rowsAbove] the results change, before they are laid out. */
    fun place(rowsAbove: Int) {
        val held = held
        if (held != null && rowsAbove != this.rowsAbove) {
            this.held = null
            // On a page that fits its panel the list stops at its ends, which keeps every row in sight anyway.
            list.requestScrollToItem(held.index + rowsAbove - this.rowsAbove, -held.offset)
        }
        this.rowsAbove = rowsAbove
    }

    /** Lets go of the held row once the viewer scrolls, for as long as the page shows. */
    suspend fun follow() {
        snapshotFlow { list.isScrollInProgress }.collect { scrolling -> if (scrolling) held = null }
    }

    private class Held(val index: Int, val offset: Int)
}
