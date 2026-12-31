package eu.kanade.presentation.library.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.entry.ui.grid.CommonEntryItemDefaults
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.TravelExplore
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.layout.CoverGrid
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.layout.RowGridColumn
import app.katari.presentation.kit.layout.ShelfBooks
import app.katari.presentation.kit.layout.ShelfGrid
import app.katari.presentation.kit.layout.coverGridCells
import app.katari.presentation.kit.layout.coverListCells
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.presentation.filter.HiddenByFiltersLine
import eu.kanade.presentation.filter.HiddenBySourcesLine
import eu.kanade.presentation.filter.ShowSourcesButton
import eu.kanade.presentation.library.components.BindScrollToTop
import eu.kanade.presentation.library.components.GlobalSearchItem
import eu.kanade.presentation.library.components.LibraryComfortableGridEntry
import eu.kanade.presentation.library.components.LibraryCompactGridEntry
import eu.kanade.presentation.library.components.LibraryDisplaySettings
import eu.kanade.presentation.library.components.LibraryListEntry
import eu.kanade.presentation.library.components.LibraryPageClicks
import eu.kanade.presentation.library.components.LibraryScrollToTopTarget
import eu.kanade.presentation.library.components.LibrarySpine
import eu.kanade.presentation.library.filter.HiddenTitleActions
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.tachiyomi.ui.library.LibraryFiltering
import eu.kanade.tachiyomi.ui.library.LibraryPage
import eu.kanade.tachiyomi.ui.library.displayTitle
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Search results from every library page in one scroll: each page with matches gets a header and a short preview,
 * which "See all" opens in place. What the filters hide is counted, as a search looks past them.
 */
@Composable
internal fun LibrarySearchResults(
    pages: List<LibraryPage>,
    searchQuery: String,
    contentPadding: PaddingValues,
    selection: Set<LibraryItemKey>,
    getItemsForPage: (LibraryPage) -> List<LibraryItem>,
    getDisplayMode: (Int) -> PreferenceMutableState<LibraryDisplayMode>,
    sizing: CoverSizing,
    displaySettingsForPage: (LibraryPage) -> LibraryDisplaySettings,
    pageClicks: LibraryPageClicks,
    onClickContinueReading: ((LibraryItem) -> Unit)?,
    isContinueReadingAvailable: (LibraryItem) -> Boolean,
    filtering: LibraryFiltering,
    hiddenTitleActions: HiddenTitleActions,
    onGlobalSearchClicked: (() -> Unit)?,
    scrollToTopTarget: LibraryScrollToTopTarget,
    modifier: Modifier = Modifier,
) {
    val sections = pages
        .map { page -> page to getItemsForPage(page) }
        .filter { (_, items) -> items.isNotEmpty() }
    if (sections.isEmpty()) {
        LibrarySearchNoResults(
            searchQuery = searchQuery,
            filtering = filtering,
            hiddenTitleActions = hiddenTitleActions,
            contentPadding = contentPadding,
            onGlobalSearchClicked = onGlobalSearchClicked,
            modifier = modifier,
        )
        return
    }
    val displayMode by getDisplayMode(0)
    val gridPadding = if (displayMode == LibraryDisplayMode.List) KatariTheme.sizes.none else KatariTheme.spacing.s

    var openedPageIds by rememberSaveable { mutableStateOf(emptySet<String>()) }
    // Back ends a selection first, and leaves the search once every page is a preview again. The handler composed last
    // takes Back, and the search bar's is composed anew when a selection ends, so this one has to be too.
    val lastOpened = openedPageIds.lastOrNull { id -> sections.any { (page, _) -> page.id == id } }
    if (lastOpened != null && selection.isEmpty()) {
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            onBackCompleted = { openedPageIds -= lastOpened },
        )
    }
    val gridState = rememberLazyGridState()
    BindScrollToTop(scrollToTopTarget, gridState) { gridState.animateScrollToItem(0) }
    val results: @Composable (cells: GridCells, contentPadding: PaddingValues) -> Unit =
        { cells, gridContentPadding ->
            LibrarySearchResultsGrid(
                cells = cells,
                sizing = sizing,
                contentPadding = gridContentPadding + PaddingValues(gridPadding),
                gridState = gridState,
                sections = sections,
                searchQuery = searchQuery,
                displayMode = displayMode,
                selection = selection,
                displaySettingsForPage = displaySettingsForPage,
                pageClicks = pageClicks,
                onClickContinueReading = onClickContinueReading,
                isContinueReadingAvailable = isContinueReadingAvailable,
                openedPageIds = openedPageIds,
                onOpenChange = { page, open ->
                    openedPageIds = if (open) openedPageIds + page.id else openedPageIds - page.id
                },
                filtering = filtering,
                hiddenTitleActions = hiddenTitleActions,
                onGlobalSearchClicked = onGlobalSearchClicked,
            )
        }
    if (displayMode == LibraryDisplayMode.List) {
        RowGridColumn(contentPadding, modifier.fillMaxSize()) { cells, rowPadding -> results(cells, rowPadding) }
    } else {
        val cells = if (displayMode == LibraryDisplayMode.ComfortableList) {
            coverListCells()
        } else {
            coverGridCells(sizing.size)
        }
        Box(modifier = modifier.fillMaxSize()) { results(cells, contentPadding) }
    }
}

@Composable
private fun LibrarySearchResultsGrid(
    cells: GridCells,
    sizing: CoverSizing,
    contentPadding: PaddingValues,
    gridState: LazyGridState,
    sections: List<Pair<LibraryPage, List<LibraryItem>>>,
    searchQuery: String,
    displayMode: LibraryDisplayMode,
    selection: Set<LibraryItemKey>,
    displaySettingsForPage: (LibraryPage) -> LibraryDisplaySettings,
    pageClicks: LibraryPageClicks,
    onClickContinueReading: ((LibraryItem) -> Unit)?,
    isContinueReadingAvailable: (LibraryItem) -> Boolean,
    openedPageIds: Set<String>,
    onOpenChange: (LibraryPage, open: Boolean) -> Unit,
    filtering: LibraryFiltering,
    hiddenTitleActions: HiddenTitleActions,
    onGlobalSearchClicked: (() -> Unit)?,
) {
    val defaultCategoryTitle = stringResource(MR.strings.default_category_name)
    val content: LazyGridScope.(Int) -> Unit = { columns ->
        if (onGlobalSearchClicked != null) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "library_global_search_item") {
                GlobalSearchItem(
                    searchQuery = searchQuery,
                    onClick = onGlobalSearchClicked,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (filtering.hidden.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "library_search_hidden") {
                val reset = hiddenTitleActions.resetFor(filtering, filtering.hidden, MR.strings.filters_clear)
                HiddenByFiltersLine(
                    count = filtering.hidden.size,
                    resetLabel = stringResource(reset.stringRes),
                    onReset = reset.onClick,
                    modifier = Modifier.padding(horizontal = KatariTheme.spacing.s),
                )
            }
        }
        sections.forEach { (page, items) ->
            val preview = searchResultPreview(
                items = items,
                columns = columns,
                displayMode = displayMode,
                rows = if (columns == 1) SINGLE_COLUMN_PREVIEW_ROWS else GRID_PREVIEW_ROWS,
            )
            val isOpen = page.id in openedPageIds
            val shown = if (isOpen) items else preview
            item(
                key = "search_header:${page.id}",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "library_search_header",
            ) {
                LibrarySearchSectionHeader(
                    title = page.displayTitle(defaultCategoryTitle),
                    count = items.size,
                    isOpen = isOpen,
                    onOpenChange = { open: Boolean -> onOpenChange(page, open) }.takeIf { preview.size < items.size },
                    overRowGroup = displayMode == LibraryDisplayMode.List,
                )
            }
            val displaySettings = displaySettingsForPage(page)
            itemsIndexed(
                items = shown,
                key = { _, item -> "search_item:${page.id}:${item.key}" },
                span = { _, item -> GridItemSpan(item.gridSpan(columns, displayMode)) },
                contentType = { _, _ ->
                    if (displayMode == LibraryDisplayMode.Shelf) ShelfBooks else "library_search_item"
                },
            ) { index, item ->
                val clicks = pageClicks.on(page)
                when (displayMode) {
                    LibraryDisplayMode.List -> RowGroupItem(
                        position = RowGroupPosition.of(index, shown.size),
                    ) {
                        LibraryListEntry(
                            libraryItem = item,
                            selection = selection,
                            clicks = clicks,
                            onClickContinueReading = onClickContinueReading,
                            isContinueReadingAvailable = isContinueReadingAvailable,
                            displaySettings = displaySettings,
                        )
                    }
                    LibraryDisplayMode.CompactGrid, LibraryDisplayMode.CoverOnlyGrid -> LibraryCompactGridEntry(
                        libraryItem = item,
                        showTitle = displayMode is LibraryDisplayMode.CompactGrid,
                        selection = selection,
                        clicks = clicks,
                        onClickContinueReading = onClickContinueReading,
                        isContinueReadingAvailable = isContinueReadingAvailable,
                        displaySettings = displaySettings,
                    )
                    LibraryDisplayMode.Shelf -> LibrarySpine(
                        item = item,
                        selection = selection,
                        clicks = clicks,
                        onClickContinueReading = onClickContinueReading,
                        isContinueReadingAvailable = isContinueReadingAvailable,
                        displaySettings = displaySettings,
                    )
                    LibraryDisplayMode.ComfortableGrid, LibraryDisplayMode.ComfortableList ->
                        LibraryComfortableGridEntry(
                            libraryItem = item,
                            selection = selection,
                            clicks = clicks,
                            onClickContinueReading = onClickContinueReading,
                            isContinueReadingAvailable = isContinueReadingAvailable,
                            displaySettings = displaySettings,
                        )
                }
            }
        }
        val hiddenBySources = filtering.hiddenBySources
        if (hiddenBySources > 0) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "library_search_hidden_by_sources") {
                HiddenBySourcesLine(
                    text = pluralStringResource(
                        MR.plurals.library_search_more_hidden_by_sources,
                        hiddenBySources,
                        hiddenBySources,
                        searchQuery,
                    ),
                    onShowSources = hiddenTitleActions.onShowSources,
                    modifier = Modifier.padding(horizontal = KatariTheme.spacing.s),
                )
            }
        }
    }
    if (displayMode == LibraryDisplayMode.Shelf) {
        ShelfGrid(
            sizing = sizing,
            state = gridState,
            contentPadding = contentPadding,
            fastScroll = true,
            content = content,
        )
        return
    }
    CoverGrid(
        columns = cells,
        state = gridState,
        contentPadding = contentPadding,
        fastScroll = true,
        // List rows are slices of one card per section, so no gap may open between them.
        verticalArrangement = Arrangement.spacedBy(
            if (displayMode == LibraryDisplayMode.List) {
                KatariTheme.sizes.none
            } else {
                CommonEntryItemDefaults.GridVerticalSpacer
            },
        ),
        horizontalArrangement = Arrangement.spacedBy(CommonEntryItemDefaults.GridHorizontalSpacer),
        sizing = sizing.takeIf { displayMode.usesCoverSize },
        content = content,
    )
}

/** Names the query that matched nothing, or only titles that are hidden, and offers to look for it in sources instead. */
@Composable
private fun LibrarySearchNoResults(
    searchQuery: String,
    filtering: LibraryFiltering,
    hiddenTitleActions: HiddenTitleActions,
    contentPadding: PaddingValues,
    onGlobalSearchClicked: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val hidden = filtering.hidden
    val hiddenBySources = filtering.hiddenBySources
    val matchesNothing = hidden.isEmpty() && hiddenBySources == 0
    EmptyScreen(
        message = when {
            hidden.isNotEmpty() -> pluralStringResource(
                MR.plurals.library_search_hidden_by_filters,
                hidden.size,
                hidden.size,
                searchQuery,
            )
            hiddenBySources > 0 -> pluralStringResource(
                MR.plurals.library_search_hidden_by_sources,
                hiddenBySources,
                hiddenBySources,
                searchQuery,
            )
            else -> stringResource(MR.strings.library_search_no_match, searchQuery)
        },
        reason = EmptyReason.NoMatch,
        modifier = modifier.padding(contentPadding),
        actions = if (hidden.isEmpty()) null else listOf(hiddenTitleActions.resetFor(filtering, hidden)),
    ) {
        if (hidden.isEmpty() && hiddenBySources > 0) {
            ShowSourcesButton(hiddenTitleActions.onShowSources, Modifier.padding(top = KatariTheme.spacing.xl))
        }
        if (onGlobalSearchClicked != null) {
            Button(
                label = stringResource(MR.strings.library_search_sources_for, searchQuery),
                onClick = onGlobalSearchClicked,
                modifier = Modifier
                    .padding(top = KatariTheme.spacing.xl)
                    .then(if (matchesNothing) Modifier.firstKeyLandsHere() else Modifier),
                style = ButtonStyle.Tonal,
                icon = MaterialSymbols.Rounded.TravelExplore,
            )
        }
        if (matchesNothing) {
            Text(
                text = stringResource(MR.strings.library_search_no_match_tip),
                modifier = Modifier.padding(top = KatariTheme.spacing.l),
                role = TextRole.Supporting,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * A page's heading in the results, whose button shows all of them or only the preview again; null [onOpenChange] means
 * the preview is all of them. [overRowGroup] lines it up with the card of list rows under it.
 */
@Composable
private fun LibrarySearchSectionHeader(
    title: String,
    count: Int,
    isOpen: Boolean,
    onOpenChange: ((Boolean) -> Unit)?,
    overRowGroup: Boolean,
) {
    val openButton: (@Composable RowScope.() -> Unit)? = onOpenChange?.let {
        {
            Button(
                label = stringResource(if (isOpen) MR.strings.action_show_less else MR.strings.action_see_all),
                onClick = { it(!isOpen) },
                style = ButtonStyle.Text,
            )
        }
    }
    if (overRowGroup) {
        RowGroupHeader(
            text = title,
            modifier = Modifier.semantics { heading() },
            trailing = { Text(text = count.toString(), role = TextRole.Supporting) },
            actions = openButton,
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() }
            .padding(start = KatariTheme.spacing.s, top = KatariTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f, fill = false),
                role = TextRole.GroupLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = count.toString(),
                role = TextRole.Supporting,
            )
        }
        openButton?.invoke(this)
    }
}

/** The first [rows] rows of a page's results, where a landscape cover takes two cells as it does on the page. */
private fun searchResultPreview(
    items: List<LibraryItem>,
    columns: Int,
    displayMode: LibraryDisplayMode,
    rows: Int,
): List<LibraryItem> {
    var remainingCells = columns * rows
    return items.takeWhile { item ->
        val span = item.gridSpan(columns, displayMode)
        if (span > remainingCells) return@takeWhile false
        remainingCells -= span
        true
    }
}

private fun LibraryItem.gridSpan(columns: Int, displayMode: LibraryDisplayMode): Int {
    val wide = sourceItemOrientation == EntryItemOrientation.HORIZONTAL && displayMode != LibraryDisplayMode.Shelf
    return if (wide) minOf(2, columns) else 1
}

private const val GRID_PREVIEW_ROWS = 2
private const val SINGLE_COLUMN_PREVIEW_ROWS = 4
