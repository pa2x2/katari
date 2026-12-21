package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.presentation.kit.chip.FloatingChip
import kotlinx.coroutines.flow.first
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource

/**
 * The chip that jumps to the feed's new items, which goes away once any of them is on screen, and the reader reaching
 * the newest item: that marks them viewed. [rowCount] is the number of rows the viewport lays out for the current
 * state, [newRowCount] how many of them are above the seen line; until it lays them out, the viewport still describes
 * the previous rows.
 */
@Composable
internal fun FeedNewItemsIndicator(
    state: FeedViewModel.State,
    viewModel: FeedViewModel<*>,
    rowCount: Int,
    newRowCount: Int,
    viewportKey: Any?,
    viewport: () -> FeedViewport,
    onScrollToNewest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(viewportKey, state.newItems, rowCount) {
        if (state.newItems?.viewed != false) return@LaunchedEffect

        snapshotFlow(viewport)
            .first { it.totalItemsCount >= rowCount && !it.canScrollBackward }
        viewModel.markNewItemsViewed()
    }

    val newestItem = state.itemRefs.firstOrNull()
    LaunchedEffect(viewportKey, newestItem, state.newItemsShownTop, rowCount, newRowCount) {
        if (newRowCount == 0 || state.newItemsShownTop == newestItem) return@LaunchedEffect

        snapshotFlow(viewport)
            .first { it.totalItemsCount >= rowCount && it.firstVisibleRow < newRowCount }
        viewModel.newItemsShown()
    }

    // Reading the viewport directly would recompose on every scrolled frame through layout info.
    val currentViewport by rememberUpdatedState(viewport)
    val canScrollBackward by remember { derivedStateOf { currentViewport().canScrollBackward } }
    if (!shouldShowNewItemsChip(state, canScrollBackward)) return

    NewItemsChip(
        count = state.newItemCount,
        isLoading = state.gapLoad != null,
        onClick = onScrollToNewest,
        modifier = modifier,
    )
}

internal fun shouldShowNewItemsChip(
    state: FeedViewModel.State,
    canScrollBackward: Boolean,
): Boolean {
    return state.newItemCount > 0 &&
        !state.isRefreshing &&
        canScrollBackward &&
        state.newItemsShownTop != state.itemRefs.firstOrNull()
}

internal data class FeedViewport(
    val canScrollBackward: Boolean,
    val totalItemsCount: Int,
    val firstVisibleRow: Int,
)

@Composable
internal fun NewItemsChip(
    count: Int,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FloatingChip(
        label = pluralStringResource(MR.plurals.browse_feed_new_items, count, count),
        icon = MaterialSymbols.Rounded.KeyboardArrowUp,
        onClick = onClick,
        modifier = modifier,
        loading = isLoading,
    )
}
