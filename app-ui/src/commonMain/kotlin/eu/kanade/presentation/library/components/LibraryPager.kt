package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.layout.coverGridCells
import app.katari.presentation.kit.layout.coverListCells
import app.katari.presentation.kit.pager.HorizontalPager
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.presentation.filter.HiddenBySourcesLine
import eu.kanade.presentation.library.filter.HiddenTitleActions
import eu.kanade.presentation.library.filter.libraryFilterSummary
import eu.kanade.tachiyomi.ui.library.LibraryFiltering
import eu.kanade.tachiyomi.ui.library.LibraryPage
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun LibraryPager(
    state: PagerState,
    contentPadding: PaddingValues,
    filtering: LibraryFiltering,
    hiddenTitleActions: HiddenTitleActions,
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
        handsSwipesOn = true,
    ) { page ->
        if (page !in ((state.currentPage - 1)..(state.currentPage + 1))) {
            // To make sure only one offscreen page is being composed
            return@HorizontalPager
        }
        val libraryPage = getPageForIndex(page)
        val items = getItemsForPage(libraryPage)

        if (items.isEmpty()) {
            LibraryPageEmptyScreen(
                page = libraryPage,
                filtering = filtering,
                hiddenTitleActions = hiddenTitleActions,
                contentPadding = contentPadding,
            )
            return@HorizontalPager
        }

        val hiddenBySources = hiddenBySourcesLine(filtering, hiddenTitleActions)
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
                    end = hiddenBySources,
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
                    end = hiddenBySources,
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
                    end = hiddenBySources,
                )
            }
            LibraryDisplayMode.Shelf -> LibraryShelf(
                items = items,
                sizing = sizing,
                contentPadding = contentPadding,
                selection = selection,
                clicks = clicks,
                onClickContinueReading = onClickContinueReading,
                isContinueReadingAvailable = isContinueReadingAvailable,
                displaySettings = displaySettings,
                scrollToTopTarget = pageScrollToTopTarget,
                order = libraryPage.order,
                end = hiddenBySources,
            )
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
                end = hiddenBySources,
            )
        }
    }
}

/** @param page null when the library shows no page at all, as its filters hide everything. */
@Composable
internal fun LibraryPageEmptyScreen(
    page: LibraryPage?,
    filtering: LibraryFiltering,
    hiddenTitleActions: HiddenTitleActions,
    contentPadding: PaddingValues,
) {
    val modifier = Modifier.padding(contentPadding)
    val hidden = filtering.hiddenFrom(page)
    if (hidden.isEmpty()) {
        EmptyScreen(stringRes = MR.strings.information_no_manga_group, modifier = modifier) {
            hiddenBySourcesLine(filtering, hiddenTitleActions)?.invoke()
        }
        return
    }
    val hiding = if (filtering.isDownloadedOnlyHiding(hidden)) {
        stringResource(MR.strings.label_downloaded_only)
    } else {
        libraryFilterSummary(filtering)
    }
    EmptyScreen(
        message = stringResource(MR.strings.library_no_match, hiding),
        modifier = modifier,
        reason = EmptyReason.NoMatch,
        actions = listOf(hiddenTitleActions.resetFor(filtering, hidden)),
    )
}

/** "6 titles hidden, their sources are off · Show sources"; null while no title is. */
private fun hiddenBySourcesLine(
    filtering: LibraryFiltering,
    hiddenTitleActions: HiddenTitleActions,
): (@Composable () -> Unit)? {
    val count = filtering.hiddenBySources
    if (count == 0) return null
    return {
        HiddenBySourcesLine(
            text = pluralStringResource(MR.plurals.titles_hidden_by_sources, count, count),
            onShowSources = hiddenTitleActions.onShowSources,
        )
    }
}
