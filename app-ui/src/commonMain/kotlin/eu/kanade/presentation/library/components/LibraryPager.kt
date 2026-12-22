package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.coverGridCells
import app.katari.presentation.kit.layout.coverListCells
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.pager.HorizontalPager
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.tachiyomi.ui.library.LibraryPage
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun LibraryPager(
    state: PagerState,
    contentPadding: PaddingValues,
    hasActiveFilters: Boolean,
    selection: Set<LibraryItemKey>,
    getPageForIndex: (Int) -> LibraryPage,
    getDisplayMode: (Int) -> PreferenceMutableState<LibraryDisplayMode>,
    sizing: CoverSizing,
    getItemsForPage: (LibraryPage) -> List<LibraryItem>,
    displaySettingsForPage: (LibraryPage) -> LibraryDisplaySettings,
    pageClicks: LibraryPageClicks,
    onClickContinueReading: ((LibraryItem) -> Unit)?,
    isContinueReadingAvailable: (LibraryItem) -> Boolean,
    scrollToTopTarget: LibraryScrollToTopTarget,
) {
    HorizontalPager(
        modifier = Modifier.fillMaxSize(),
        state = state,
        verticalAlignment = Alignment.Top,
    ) { page ->
        if (page !in ((state.currentPage - 1)..(state.currentPage + 1))) {
            // To make sure only one offscreen page is being composed
            return@HorizontalPager
        }
        val libraryPage = getPageForIndex(page)
        val items = getItemsForPage(libraryPage)

        if (items.isEmpty()) {
            LibraryPageEmptyScreen(
                hasActiveFilters = hasActiveFilters,
                contentPadding = contentPadding,
            )
            return@HorizontalPager
        }

        val displayMode by getDisplayMode(page)
        val displaySettings = displaySettingsForPage(libraryPage)
        val pageScrollToTopTarget = scrollToTopTarget.takeIf { page == state.currentPage }
        val clicks = pageClicks.on(libraryPage)

        when (displayMode) {
            LibraryDisplayMode.List -> {
                LibraryList(
                    items = items,
                    contentPadding = contentPadding,
                    selection = selection,
                    clicks = clicks,
                    onClickContinueReading = onClickContinueReading,
                    isContinueReadingAvailable = isContinueReadingAvailable,
                    displaySettings = displaySettings,
                    scrollToTopTarget = pageScrollToTopTarget,
                    order = libraryPage.order,
                )
            }
            LibraryDisplayMode.CompactGrid, LibraryDisplayMode.CoverOnlyGrid -> {
                LibraryCompactGrid(
                    items = items,
                    showTitle = displayMode is LibraryDisplayMode.CompactGrid,
                    columns = coverGridCells(sizing.size),
                    sizing = sizing,
                    contentPadding = contentPadding,
                    selection = selection,
                    clicks = clicks,
                    onClickContinueReading = onClickContinueReading,
                    isContinueReadingAvailable = isContinueReadingAvailable,
                    displaySettings = displaySettings,
                    scrollToTopTarget = pageScrollToTopTarget,
                    order = libraryPage.order,
                )
            }
            LibraryDisplayMode.ComfortableGrid -> {
                LibraryComfortableGrid(
                    items = items,
                    columns = coverGridCells(sizing.size),
                    sizing = sizing,
                    contentPadding = contentPadding,
                    selection = selection,
                    clicks = clicks,
                    onClickContinueReading = onClickContinueReading,
                    isContinueReadingAvailable = isContinueReadingAvailable,
                    displaySettings = displaySettings,
                    scrollToTopTarget = pageScrollToTopTarget,
                    order = libraryPage.order,
                )
            }
            LibraryDisplayMode.ComfortableList -> LibraryComfortableGrid(
                items = items,
                columns = coverListCells(),
                sizing = null,
                contentPadding = contentPadding,
                selection = selection,
                clicks = clicks,
                onClickContinueReading = onClickContinueReading,
                isContinueReadingAvailable = isContinueReadingAvailable,
                displaySettings = displaySettings,
                scrollToTopTarget = pageScrollToTopTarget,
                order = libraryPage.order,
            )
        }
    }
}

@Composable
fun LibraryPageEmptyScreen(
    hasActiveFilters: Boolean,
    contentPadding: PaddingValues,
) {
    // A lazy column so an empty page still drives pull-to-refresh and the collapsing group header.
    RowList(
        fastScroll = true,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding + PaddingValues(KatariTheme.spacing.s),
    ) {
        item {
            if (hasActiveFilters) {
                Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    NoResults(message = stringResource(MR.strings.error_no_match))
                }
            } else {
                EmptyScreen(
                    stringRes = MR.strings.information_no_manga_group,
                    modifier = Modifier.fillParentMaxSize(),
                )
            }
        }
    }
}
