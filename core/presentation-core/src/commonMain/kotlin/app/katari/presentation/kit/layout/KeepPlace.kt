package app.katari.presentation.kit.layout

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.filter

/**
 * Keeps the title at the top of a grid where it is while the grid's [columnCount] or [width] changes, such as when the
 * window is resized or the phone is turned. By itself a lazy grid holds on to the first title of its top line, which
 * another column count puts at the end of an earlier line: every change then goes back by up to a line, and dragging a
 * window's edge makes many. The title is held until the grid is scrolled, so narrowing the window and widening it again
 * ends where it began.
 */
@Composable
internal fun KeepPlace(state: LazyGridState, columnCount: Int, width: Dp) {
    val place = remember(state) { GridPlace(state) }
    LaunchedEffect(place) {
        snapshotFlow { state.isScrollInProgress }.filter { it }.collect { place.forget() }
    }
    // Composed while the grid around it is measured, so this comes before the grid lays the new columns out
    SideEffect { place.onSize(columnCount, width) }
}

private class GridPlace(private val state: LazyGridState) {
    private var columns = 0
    private var width = Dp.Unspecified
    private var title: Any? = null
    private var top = 0

    fun forget() {
        title = null
    }

    fun onSize(columns: Int, width: Dp) {
        val first = this.columns == 0
        if (this.columns == columns && this.width == width) return
        this.columns = columns
        this.width = width
        if (first) return
        // Reading the layout as state would compose the grid's surroundings again with every scroll
        val items = Snapshot.withoutReadObservation { state.layoutInfo.visibleItemsInfo }
        val held = title?.let { key -> items.find { it.key == key } }
            ?: items.find { it.offset.y >= 0 }?.also { hold(it.key, it.offset.y) }
            // One item taller than the grid
            ?: items.firstOrNull()?.also { hold(it.key, it.offset.y) }
            ?: return
        state.requestScrollToItem(held.index, scrollOffset = -top)
    }

    private fun hold(key: Any, y: Int) {
        title = key
        top = y
    }
}
