package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceInfo
import app.katari.presentation.kit.layout.CardFlow
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.browse.components.GlobalSearchCardRow
import eu.kanade.presentation.browse.components.GlobalSearchErrorResultItem
import eu.kanade.presentation.browse.components.GlobalSearchLoadingResultItem
import eu.kanade.presentation.browse.components.GlobalSearchResultItem
import eu.kanade.presentation.browse.components.GlobalSearchToolbar
import eu.kanade.presentation.browse.components.NOTHING_FOUND_KEY
import eu.kanade.presentation.browse.components.NothingFoundScreen
import eu.kanade.presentation.browse.components.SEARCH_OFFLINE_KEY
import eu.kanade.presentation.browse.components.SEARCH_PROGRESS_KEY
import eu.kanade.presentation.browse.components.SearchOfflineScreen
import eu.kanade.presentation.browse.components.catalogShowsTypeBadge
import eu.kanade.presentation.browse.components.nothingFoundHeader
import eu.kanade.presentation.browse.components.searchOfflineHeader
import eu.kanade.presentation.browse.components.searchProgressLine
import eu.kanade.presentation.browse.components.searchingSources
import eu.kanade.presentation.browse.components.sourceOrigin
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchItemResult
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchViewModel
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.model.CoverSize

@Composable
fun MigrateSearchScreen(
    state: SearchViewModel.State,
    fromSourceId: Long?,
    navigateUp: () -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onChangeSearchFilter: (SourceFilter) -> Unit,
    onToggleResults: () -> Unit,
    getEntryState: @Composable (Entry) -> State<Entry>,
    onClickSource: (EntryCatalogueSourceInfo) -> Unit,
    onClickItem: (Entry) -> Unit,
    onLongClickItem: (Entry) -> Unit,
    coverSize: CoverSize,
    typeBadges: Boolean,
    onRetry: (EntryCatalogueSourceInfo) -> Unit,
    flowState: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
) {
    val searchFromTop = { query: String ->
        flowState.requestScrollToItem(0)
        onSearch(query)
    }
    Scaffold(
        frame = ScreenFrame.Wide,
        topBar = {
            GlobalSearchToolbar(
                searchQuery = state.searchQuery,
                navigateUp = navigateUp,
                onChangeSearchQuery = onChangeSearchQuery,
                onSearch = searchFromTop,
                hideSourceFilter = true,
                sourceFilter = state.sourceFilter,
                onChangeSearchFilter = onChangeSearchFilter,
                onlyShowHasResults = state.onlyShowHasResults,
                onToggleResults = onToggleResults,
                entryTypeChip = null,
            )
        },
    ) { paddingValues ->
        MigrateSearchContent(
            coverSize = coverSize,
            typeBadges = typeBadges,
            fromSourceId = fromSourceId,
            items = state.filteredItems,
            nothingFound = state.nothingFound,
            offline = state.offline,
            answered = state.progress,
            total = state.total,
            contentPadding = paddingValues,
            flowState = flowState,
            onRetry = onRetry,
            onRetryAll = { searchFromTop(state.searchQuery.orEmpty()) },
            getEntryState = getEntryState,
            onClickSource = onClickSource,
            onClickItem = onClickItem,
            onLongClickItem = onLongClickItem,
        )
    }
}

@Composable
internal fun MigrateSearchContent(
    items: Map<EntryCatalogueSourceInfo, SearchItemResult>,
    nothingFound: Boolean,
    offline: Boolean,
    answered: Int,
    total: Int,
    flowState: LazyStaggeredGridState,
    onRetry: (EntryCatalogueSourceInfo) -> Unit,
    onRetryAll: () -> Unit,
    contentPadding: PaddingValues,
    getEntryState: @Composable (Entry) -> State<Entry>,
    onClickSource: (EntryCatalogueSourceInfo) -> Unit,
    onClickItem: (Entry) -> Unit,
    onLongClickItem: (Entry) -> Unit,
    fromSourceId: Long? = null,
    coverSize: CoverSize,
    typeBadges: Boolean,
) {
    // The migration search has no source filter, so there is no wider search to offer
    val shown = when {
        offline -> items.filterValues {
            it is SearchItemResult.Loading ||
                (it is SearchItemResult.Success && !it.isEmpty)
        }
        nothingFound -> items.filterValues { it is SearchItemResult.Error }
        else -> items
    }
    if (offline && shown.isEmpty()) {
        SearchOfflineScreen(onRetryAll, Modifier.padding(contentPadding))
        return
    }
    if (nothingFound && shown.isEmpty()) {
        NothingFoundScreen(onSearchAllSources = null, Modifier.padding(contentPadding))
        return
    }
    CardFlow(
        firstItemKey = when {
            searchingSources(answered, total) -> SEARCH_PROGRESS_KEY
            offline -> SEARCH_OFFLINE_KEY
            nothingFound -> NOTHING_FOUND_KEY
            else -> shown.keys.firstOrNull()?.id
        },
        state = flowState,
        contentPadding = contentPadding + PaddingValues(top = KatariTheme.spacing.s),
    ) {
        if (searchingSources(answered, total)) searchProgressLine(answered, total)
        if (offline) {
            searchOfflineHeader(onRetryAll)
        } else if (nothingFound) {
            nothingFoundHeader(onSearchAllSources = null)
        }
        shown.forEach { (source, result) ->
            item(key = source.id) {
                GlobalSearchResultItem(
                    title = fromSourceId?.let {
                        "▶ ${source.name}".takeIf { source.id == fromSourceId }
                    } ?: source.name,
                    subtitle = sourceOrigin(
                        LocaleHelper.getSourceDisplayName(source.language, currentPlatformContext()),
                        source.id,
                    ),
                    sourceId = source.id,
                    onClick = { onClickSource(source) },
                    modifier = itemMotion(),
                ) {
                    when (result) {
                        SearchItemResult.Loading -> {
                            GlobalSearchLoadingResultItem()
                        }
                        is SearchItemResult.Success -> {
                            GlobalSearchCardRow(
                                coverSize = coverSize,
                                showsTypeBadge = catalogShowsTypeBadge(source.supportedEntryTypes, typeBadges),
                                titles = result.result,
                                getEntryState = getEntryState,
                                sourceItemOrientation = source.itemOrientation,
                                onClick = onClickItem,
                                onLongClick = onLongClickItem,
                            )
                        }
                        is SearchItemResult.Error -> {
                            GlobalSearchErrorResultItem(source.id, result.throwable, onRetry = { onRetry(source) })
                        }
                    }
                }
            }
        }
    }
}
