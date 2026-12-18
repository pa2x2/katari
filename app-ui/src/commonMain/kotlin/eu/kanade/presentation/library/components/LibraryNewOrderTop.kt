package eu.kanade.presentation.library.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import eu.kanade.tachiyomi.ui.library.LibraryPageOrder
import tachiyomi.domain.library.model.LibrarySort

/**
 * Starts a page at its top when its [order] is replaced. A lazy list keeps the entry that was first on screen in view
 * when its items change, which suits entries joining or leaving a page, but in a new order it would follow that entry
 * to wherever it now ranks. [requestScrollToTop] must take effect with the next layout, as `requestScrollToItem` does,
 * so that layout never shows the followed position. The order last shown is saved, so a page that comes back on screen
 * after its order was replaced also starts at its top.
 */
@Composable
internal fun StartNewOrderAtTop(order: LibraryPageOrder?, requestScrollToTop: () -> Unit) {
    var shownOrder by rememberSaveable(stateSaver = LibraryPageOrderSaver) { mutableStateOf(order) }
    SideEffect {
        if (order != shownOrder) {
            shownOrder = order
            requestScrollToTop()
        }
    }
}

private val LibraryPageOrderSaver = Saver<LibraryPageOrder?, List<Long>>(
    save = { order -> order?.run { listOfNotNull(type.flag, direction.flag, randomSeed?.toLong()) } },
    restore = { saved ->
        LibraryPageOrder(
            type = LibrarySort.Type.valueOf(saved[0]),
            direction = LibrarySort.Direction.valueOf(saved[1]),
            randomSeed = saved.getOrNull(2)?.toInt(),
        )
    },
)
