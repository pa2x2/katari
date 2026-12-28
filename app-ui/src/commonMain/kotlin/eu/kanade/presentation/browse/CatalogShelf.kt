package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import app.katari.entry.ui.grid.EntrySpineItem
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.layout.ShelfBooks
import app.katari.presentation.kit.layout.ShelfGrid
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.surface.BlankSpine
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.browse.components.BrowseSourceLoadingItem
import eu.kanade.presentation.browse.immersive.EntryImmersivePositionState
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.domain.source.model.CatalogListItem
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** A source's titles as books on shelves. Blank ones stand where the next page is on its way. */
@Composable
internal fun CatalogShelf(
    catalogList: LazyPagingItems<StateFlow<CatalogListItem?>>,
    sizing: CoverSizing,
    contentPadding: PaddingValues,
    selectedIds: Set<Long>,
    onItemClick: (CatalogListItem) -> Unit,
    onItemLongClick: (CatalogListItem) -> Unit,
    itemMenu: @Composable (CatalogListItem) -> Unit,
    positionState: EntryImmersivePositionState?,
) {
    val prependItemCount = if (catalogList.loadState.prepend is LoadState.Loading) 1 else 0
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = catalogLazyIndex(
            catalogItemIndex = positionState?.itemIndex ?: 0,
            prependItemCount = prependItemCount,
            itemCount = catalogList.itemCount,
        ),
    )
    TrackCatalogPosition(
        positionState = positionState,
        prependItemCount = prependItemCount,
        itemCount = catalogList.itemCount,
        firstVisibleItemIndex = { gridState.firstVisibleItemIndex },
    )

    ShelfGrid(
        sizing = sizing,
        state = gridState,
        contentPadding = contentPadding + PaddingValues(KatariTheme.spacing.s),
    ) { columns ->
        if (prependItemCount > 0) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                BrowseSourceLoadingItem()
            }
        }

        items(
            count = catalogList.itemCount,
            key = { index -> catalogList.peek(index)?.value?.id ?: "catalog-shelf-$index" },
            contentType = { ShelfBooks },
        ) { index ->
            val item = catalogList[index]?.collectAsState()?.value ?: return@items
            Box {
                EntrySpineItem(
                    coverData = item.cover,
                    title = item.title,
                    onClick = { onItemClick(item) },
                    onLongClick = { onItemLongClick(item) },
                    isSelected = item.id in selectedIds,
                    faded = item.favorite,
                    status = if (item.favorite) stringResource(MR.strings.in_library) else null,
                )
                itemMenu(item)
            }
        }

        if (catalogList.loadState.refresh is LoadState.Loading ||
            catalogList.loadState.append is LoadState.Loading
        ) {
            items(count = columns, contentType = { ShelfBooks }) { index -> BlankSpine(index) }
        }
    }
}
