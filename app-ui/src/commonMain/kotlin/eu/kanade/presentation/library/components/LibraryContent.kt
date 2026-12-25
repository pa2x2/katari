package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.layout.CoverSizing
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.presentation.library.filter.HiddenTitleActions
import eu.kanade.presentation.library.search.LibrarySearchResults
import eu.kanade.presentation.library.search.LibrarySearchTips
import eu.kanade.presentation.library.update.rememberAwaitingUpdateState
import eu.kanade.tachiyomi.ui.library.LibraryFiltering
import eu.kanade.tachiyomi.ui.library.LibraryPage
import eu.kanade.tachiyomi.ui.library.LibraryPageTab
import kotlinx.coroutines.launch
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.domain.library.update.model.LibraryUpdateState

@Composable
internal fun SharedLibraryContent(
    pages: List<LibraryPage>,
    selection: Set<LibraryItemKey>,
    contentPadding: PaddingValues,
    currentPage: Int,
    filtering: LibraryFiltering,
    hiddenTitleActions: HiddenTitleActions,
    showPageTabs: Boolean,
    showItemCounts: Boolean,
    onChangeCurrentPage: (Int) -> Unit,
    onRefresh: (suspend () -> Boolean)?,
    updateState: LibraryUpdateState?,
    onCancelUpdate: () -> Unit,
    notice: @Composable () -> Unit,
    scrollToTopTarget: LibraryScrollToTopTarget,
    pageContent: @Composable (pagerState: PagerState, page: Int, libraryPage: LibraryPage?) -> Unit,
) {
    FramedContent(modifier = Modifier.padding(top = contentPadding.calculateTopPadding())) {
        Column {
            // The model owns the active page: it persists it per profile and re-resolves it when the pages are regrouped.
            // A saveable pager would restore its own page when the tab comes back and contend with the model's.
            val latestPages by rememberUpdatedState(pages)
            val pagerState = remember { PagerState(currentPage) { latestPages.size } }

            val scope = rememberCoroutineScope()
            var awaitingUpdate by rememberAwaitingUpdateState(updateState)

            val primaryTabs = remember(pages) {
                pages.map(LibraryPage::primaryTab).distinctBy(LibraryPageTab::id)
            }
            val activePage = pages.getOrNull(pagerState.currentPage)
            val secondaryTabs = remember(pages, activePage?.primaryTab?.id) {
                activePage?.primaryTab?.id
                    ?.let { primaryTabId ->
                        pages.filter { it.primaryTab.id == primaryTabId }
                            .mapNotNull(LibraryPage::secondaryTab)
                            .distinctBy(LibraryPageTab::id)
                    }
                    .orEmpty()
            }
            val tertiaryTabs = remember(
                pages,
                activePage?.primaryTab?.id,
                activePage?.secondaryTab?.id,
            ) {
                if (activePage?.secondaryTab == null) {
                    emptyList()
                } else {
                    pages.filter {
                        it.primaryTab.id == activePage.primaryTab.id &&
                            it.secondaryTab?.id == activePage.secondaryTab.id
                    }
                        .mapNotNull(LibraryPage::tertiaryTab)
                        .distinctBy(LibraryPageTab::id)
                }
            }

            if (showPageTabs && pages.isNotEmpty()) {
                if (primaryTabs.size > 1 || secondaryTabs.isNotEmpty() || tertiaryTabs.isNotEmpty()) {
                    LibraryTabs(
                        tabs = primaryTabs,
                        selectedTabId = activePage?.primaryTab?.id,
                        showItemCounts = showItemCounts,
                        onTabItemClick = { selectedTab ->
                            val targetPageIndex = pages.indexOfFirst { it.primaryTab.id == selectedTab.id }
                            if (targetPageIndex < 0) return@LibraryTabs
                            scope.launch {
                                pagerState.animateScrollToPage(targetPageIndex)
                            }
                        },
                    )
                }
            }

            LibraryUpdateStrip(state = updateState, onCancel = onCancelUpdate)
            notice()

            PullRefresh(
                refreshing = awaitingUpdate,
                enabled = onRefresh != null && selection.isEmpty(),
                onRefresh = {
                    scope.launch {
                        if (onRefresh?.invoke() == true) awaitingUpdate = true
                    }
                },
            ) {
                if (pages.isEmpty()) {
                    LibraryPageEmptyScreen(
                        page = null,
                        filtering = filtering,
                        hiddenTitleActions = hiddenTitleActions,
                        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                    )
                    return@PullRefresh
                }
                val chipLevels = if (showPageTabs) {
                    buildList {
                        if (secondaryTabs.isNotEmpty()) {
                            add(
                                LibraryGroupChipLevel(
                                    tabs = secondaryTabs,
                                    selectedTabId = activePage?.secondaryTab?.id,
                                    onSelect = { selectedTab ->
                                        val targetPageIndex = pages.indexOfFirst {
                                            it.primaryTab.id == activePage?.primaryTab?.id &&
                                                it.secondaryTab?.id == selectedTab.id
                                        }
                                        if (targetPageIndex >= 0) {
                                            scope.launch { pagerState.animateScrollToPage(targetPageIndex) }
                                        }
                                    },
                                ),
                            )
                        }
                        if (tertiaryTabs.isNotEmpty() && activePage != null) {
                            add(
                                LibraryGroupChipLevel(
                                    tabs = tertiaryTabs,
                                    selectedTabId = activePage.tertiaryTab?.id,
                                    onSelect = { selectedTab ->
                                        val targetPageIndex = pages.indexOfFirst {
                                            it.primaryTab.id == activePage.primaryTab.id &&
                                                it.secondaryTab?.id == activePage.secondaryTab?.id &&
                                                it.tertiaryTab?.id == selectedTab.id
                                        }
                                        if (targetPageIndex >= 0) {
                                            scope.launch { pagerState.animateScrollToPage(targetPageIndex) }
                                        }
                                    },
                                ),
                            )
                        }
                    }
                } else {
                    emptyList()
                }
                // Lower grouping levels scroll away with the grid instead of permanently stacking tab rows.
                val headerState = rememberLibraryCollapsingHeaderState()
                BindHeaderToTop(scrollToTopTarget, headerState)
                LaunchedEffect(pagerState.settledPage) { headerState.expand() }
                LibraryCollapsingHeader(
                    state = headerState,
                    header = {
                        if (chipLevels.isNotEmpty()) {
                            LibraryGroupChipRows(
                                levels = chipLevels,
                                showItemCounts = showItemCounts,
                                modifier = Modifier.padding(vertical = KatariTheme.spacing.s),
                            )
                        }
                    },
                ) {
                    pageContent(pagerState, pagerState.currentPage, pages.getOrNull(pagerState.currentPage))
                }
            }

            LaunchedEffect(pagerState.settledPage) {
                onChangeCurrentPage(pagerState.settledPage)
            }
            // The model only picks the page itself when the pages are regrouped (grouping, filters, leaving search), so
            // follow it then. Following every change of currentPage would answer the model's echo of a settled page with
            // the index from before it, and the pager and the model would swap pages on every frame.
            LaunchedEffect(pages) {
                if (currentPage in pages.indices && currentPage != pagerState.settledPage &&
                    !pagerState.isScrollInProgress
                ) {
                    pagerState.scrollToPage(currentPage)
                }
            }
        }
    }
}

@Composable
internal fun LibraryContent(
    pages: List<LibraryPage>,
    searchQuery: String?,
    selection: Set<LibraryItemKey>,
    contentPadding: PaddingValues,
    currentPage: Int,
    filtering: LibraryFiltering,
    hiddenTitleActions: HiddenTitleActions,
    showPageTabs: Boolean,
    showItemCounts: Boolean,
    onChangeCurrentPage: (Int) -> Unit,
    onClickItem: (LibraryItem) -> Unit,
    onContinueReadingClicked: ((LibraryItem) -> Unit)?,
    isContinueReadingAvailable: (LibraryItem) -> Boolean,
    onToggleSelection: (LibraryPage, LibraryItem) -> Unit,
    onToggleRangeSelection: (LibraryPage, LibraryItem) -> Unit,
    onRefresh: (suspend () -> Boolean)?,
    updateState: LibraryUpdateState?,
    onCancelUpdate: () -> Unit,
    notice: @Composable () -> Unit,
    onGlobalSearchClicked: (() -> Unit)?,
    getDisplayMode: (Int) -> PreferenceMutableState<LibraryDisplayMode>,
    sizing: CoverSizing,
    getItemsForPage: (LibraryPage) -> List<LibraryItem>,
    displaySettingsForPage: (LibraryPage) -> LibraryDisplaySettings,
    scrollToTopTarget: LibraryScrollToTopTarget,
    showSearchTips: Boolean,
    onSearchQueryChange: (String?) -> Unit,
) {
    val pageClicks = LibraryPageClicks(
        onClick = { page, item ->
            if (selection.isNotEmpty()) {
                onToggleSelection(page, item)
            } else {
                onClickItem(item)
            }
        },
        onLongClick = { page, item ->
            if (selection.isEmpty()) {
                onToggleSelection(page, item)
            } else {
                onToggleRangeSelection(page, item)
            }
        },
        onToggle = onToggleSelection,
        onSelectRange = onToggleRangeSelection,
        onOpen = onClickItem,
    )

    if (!searchQuery.isNullOrEmpty()) {
        LibrarySearchResults(
            pages = pages,
            searchQuery = searchQuery,
            contentPadding = contentPadding,
            selection = selection,
            getItemsForPage = getItemsForPage,
            getDisplayMode = getDisplayMode,
            sizing = sizing,
            displaySettingsForPage = displaySettingsForPage,
            pageClicks = pageClicks,
            onClickContinueReading = onContinueReadingClicked,
            isContinueReadingAvailable = isContinueReadingAvailable,
            filtering = filtering,
            hiddenTitleActions = hiddenTitleActions,
            onGlobalSearchClicked = onGlobalSearchClicked,
            scrollToTopTarget = scrollToTopTarget,
        )
        return
    }

    Box {
        SharedLibraryContent(
            pages = pages,
            selection = selection,
            contentPadding = contentPadding,
            currentPage = currentPage,
            filtering = filtering,
            hiddenTitleActions = hiddenTitleActions,
            showPageTabs = showPageTabs,
            showItemCounts = showItemCounts,
            onChangeCurrentPage = onChangeCurrentPage,
            onRefresh = onRefresh,
            updateState = updateState,
            onCancelUpdate = onCancelUpdate,
            notice = notice,
            scrollToTopTarget = scrollToTopTarget,
        ) { pagerState, _, _ ->
            LibraryPager(
                state = pagerState,
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                filtering = filtering,
                hiddenTitleActions = hiddenTitleActions,
                selection = selection,
                getPageForIndex = { page -> pages[page] },
                getDisplayMode = getDisplayMode,
                sizing = sizing,
                getItemsForPage = getItemsForPage,
                displaySettingsForPage = displaySettingsForPage,
                pageClicks = pageClicks,
                onClickContinueReading = onContinueReadingClicked,
                isContinueReadingAvailable = isContinueReadingAvailable,
                scrollToTopTarget = scrollToTopTarget,
            )
        }
        // An open but empty search field: show what the query language can do.
        if (showSearchTips) {
            FramedContent(modifier = Modifier.padding(top = contentPadding.calculateTopPadding())) {
                LibrarySearchTips(
                    onInsertToken = onSearchQueryChange,
                    modifier = Modifier.padding(
                        top = KatariTheme.spacing.s,
                        start = KatariTheme.spacing.m,
                        end = KatariTheme.spacing.m,
                    ),
                )
            }
        }
    }
}
