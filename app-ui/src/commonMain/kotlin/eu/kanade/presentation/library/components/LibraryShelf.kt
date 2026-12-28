package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.katari.entry.ui.cover.toLibraryGridCoverType
import app.katari.entry.ui.grid.EntryFacingItem
import app.katari.entry.ui.grid.EntrySpineItem
import app.katari.presentation.kit.focus.OneTabStop
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.layout.ShelfBooks
import app.katari.presentation.kit.layout.ShelfGrid
import app.katari.presentation.kit.layout.facingBookSpan
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.tachiyomi.ui.library.LibraryPageOrder
import eu.kanade.tachiyomi.ui.library.inShelfOrder
import eu.kanade.tachiyomi.ui.library.lastRead
import tachiyomi.domain.entry.model.asEntryCover
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.domain.library.model.LibraryPinnedDisplayStyle
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** A page of the library as books on shelves. The one read last faces out, first on its shelf. */
@Composable
internal fun LibraryShelf(
    items: List<LibraryItem>,
    sizing: CoverSizing,
    contentPadding: PaddingValues,
    selection: Set<LibraryItemKey>,
    clicks: LibraryItemClicks,
    onClickContinueReading: ((LibraryItem) -> Unit)?,
    isContinueReadingAvailable: (LibraryItem) -> Boolean,
    displaySettings: LibraryDisplaySettings,
    scrollToTopTarget: LibraryScrollToTopTarget?,
    order: LibraryPageOrder?,
    end: (@Composable () -> Unit)?,
) {
    val gridState = rememberLazyGridState()
    val facing = remember(items) { items.lastRead() }
    val (pinned, others) = remember(items) { items.inShelfOrder().partition(LibraryItem::isPinned) }
    val facingSpan = facing?.let {
        facingBookSpan(sizing.size, it.sourceItemOrientation.toLibraryGridCoverType().ratio)
    } ?: 1
    BindScrollToTop(scrollToTopTarget, gridState) { gridState.animateScrollToItem(0) }
    StartNewOrderAtTop(order) { gridState.requestScrollToItem(0) }

    val book: @Composable (LibraryItem, Modifier) -> Unit = { item, modifier ->
        if (item == facing) {
            LibraryFacingBook(
                item = item,
                selection = selection,
                clicks = clicks,
                onClickContinueReading = onClickContinueReading,
                isContinueReadingAvailable = isContinueReadingAvailable,
                displaySettings = displaySettings,
                modifier = modifier,
            )
        } else {
            LibrarySpine(item, selection, clicks, displaySettings, modifier)
        }
    }

    ShelfGrid(
        sizing = sizing,
        modifier = Modifier.fillMaxSize(),
        state = gridState,
        contentPadding = contentPadding + PaddingValues(KatariTheme.spacing.s),
        fastScroll = true,
    ) {
        if (pinned.isNotEmpty()) {
            pinnedBooks(pinned, displaySettings.pinnedDisplayStyle, facing, facingSpan, book)
        }
        items(
            count = others.size,
            key = { others[it].key.toString() },
            span = { GridItemSpan(if (others[it] == facing) minOf(facingSpan, maxLineSpan) else 1) },
            contentType = { ShelfBooks },
        ) { index ->
            book(others[index], itemMotion(fades = false))
        }
        libraryEnd(end)
    }
}

/** The pinned titles under their heading: on shelves of their own, or on one that scrolls sideways. */
private fun LazyGridScope.pinnedBooks(
    books: List<LibraryItem>,
    style: LibraryPinnedDisplayStyle,
    facing: LibraryItem?,
    facingSpan: Int,
    book: @Composable (LibraryItem, Modifier) -> Unit,
) {
    item(key = LIBRARY_PINNED_HEADER_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = "library_pinned_header") {
        LibraryPinnedHeading(books.size)
    }
    when (style) {
        LibraryPinnedDisplayStyle.Shelf -> item(
            key = LIBRARY_PINNED_SHELF_KEY,
            span = { GridItemSpan(maxLineSpan) },
            contentType = ShelfBooks,
        ) {
            OneTabStop {
                LazyRow(
                    modifier = Modifier.shelfInputIsolation(),
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
                ) {
                    items(books, key = ::libraryPinnedItemKey) { item ->
                        book(item, itemMotion(moves = false).pinned())
                    }
                }
            }
        }
        LibraryPinnedDisplayStyle.TonalGroup -> items(
            count = books.size,
            key = { libraryPinnedItemKey(books[it]) },
            span = { GridItemSpan(if (books[it] == facing) minOf(facingSpan, maxLineSpan) else 1) },
            contentType = { ShelfBooks },
        ) { index ->
            book(books[index], itemMotion(fades = false).pinned())
        }
    }
    item(key = LIBRARY_PINNED_FOOTER_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = "library_pinned_footer") {
        LibraryPinnedFooter()
    }
}

@Composable
private fun Modifier.pinned(): Modifier {
    val pinned = stringResource(MR.strings.label_pinned)
    return semantics { stateDescription = pinned }
}

@Composable
internal fun LibrarySpine(
    item: LibraryItem,
    selection: Set<LibraryItemKey>,
    clicks: LibraryItemClicks,
    displaySettings: LibraryDisplaySettings,
    modifier: Modifier = Modifier,
) {
    EntrySpineItem(
        coverData = item.entry.asEntryCover(),
        title = item.title,
        onClick = { clicks.onClick(item) },
        onLongClick = { clicks.onLongClick(item) },
        modifier = modifier.libraryItemPointer(item, selection, clicks),
        isSelected = item.key in selection,
        foot = librarySpineFoot(item, displaySettings),
    )
}

@Composable
private fun LibraryFacingBook(
    item: LibraryItem,
    selection: Set<LibraryItemKey>,
    clicks: LibraryItemClicks,
    onClickContinueReading: ((LibraryItem) -> Unit)?,
    isContinueReadingAvailable: (LibraryItem) -> Boolean,
    displaySettings: LibraryDisplaySettings,
    modifier: Modifier = Modifier,
) {
    val wide = item.sourceItemOrientation == EntryItemOrientation.HORIZONTAL
    EntryFacingItem(
        coverData = item.entry.asEntryCover(),
        title = item.title,
        onClick = { clicks.onClick(item) },
        onLongClick = { clicks.onLongClick(item) },
        modifier = modifier.libraryItemPointer(item, selection, clicks),
        isSelected = item.key in selection,
        selectionMode = selection.isNotEmpty(),
        coverType = item.sourceItemOrientation.toLibraryGridCoverType(),
        coverContentScale = if (wide) ContentScale.Fit else ContentScale.Crop,
        coverBadgeStart = { LibraryItemProgressBadges(item, displaySettings) },
        coverBadgeEnd = { LibraryItemOriginBadges(item, displaySettings) },
        continueReadingProgress = item.progressFraction.takeIf { item.hasInProgress },
        onClickContinueReading = continueReadingAction(item, onClickContinueReading, isContinueReadingAvailable),
    )
}
