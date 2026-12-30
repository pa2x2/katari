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
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.TravelExplore
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.layout.CardFlow
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.list.itemMotion
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.browse.components.GlobalSearchErrorResultItem
import eu.kanade.presentation.browse.components.GlobalSearchItemCardRow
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
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchItem
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchItemResult
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchViewModel
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.library.model.CoverSize
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun GlobalSearchScreen(
    state: GlobalSearchViewModel.State,
    navigateUp: () -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onRetry: (EntryCatalogueSourceInfo) -> Unit,
    onChangeSearchFilter: (SourceFilter) -> Unit,
    onToggleResults: () -> Unit,
    onToggleOnlyEntryType: () -> Unit,
    getItem: @Composable (GlobalSearchItem) -> State<GlobalSearchItem>,
    onClickSource: (EntryCatalogueSourceInfo) -> Unit,
    onClickItem: (GlobalSearchItem) -> Unit,
    onLongClickItem: (GlobalSearchItem) -> Unit,
    coverSize: CoverSize,
    typeBadges: Boolean,
    // Kept across the screens that stand in for the flow, and brought back to the top by each search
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
                hideSourceFilter = false,
                sourceFilter = state.sourceFilter,
                onChangeSearchFilter = onChangeSearchFilter,
                onlyShowHasResults = state.onlyShowHasResults,
                onToggleResults = onToggleResults,
                entryTypeChip = state.entryType?.let { type ->
                    { EntryTypeChip(type = type, selected = state.onlyEntryType, onClick = onToggleOnlyEntryType) }
                },
            )
        },
    ) { paddingValues ->
        if (state.pinnedFilterHasNoSources) {
            EmptyScreen(
                stringRes = if (state.shownType == null) {
                    MR.strings.no_pinned_sources
                } else {
                    MR.strings.no_pinned_sources_of_type
                },
                modifier = Modifier.padding(paddingValues),
                actions = listOf(
                    EmptyScreenAction(
                        stringRes = MR.strings.action_search_all_sources,
                        icon = MaterialSymbols.Rounded.TravelExplore,
                        onClick = { onChangeSearchFilter(SourceFilter.All) },
                    ),
                ),
            )
        } else {
            GlobalSearchContent(
                coverSize = coverSize,
                typeBadges = typeBadges,
                items = state.filteredItems,
                nothingFound = state.nothingFound,
                offline = state.offline,
                answered = state.progress,
                total = state.total,
                onSearchAllSources = { onChangeSearchFilter(SourceFilter.All) }
                    .takeIf { state.sourceFilter == SourceFilter.PinnedOnly },
                contentPadding = paddingValues,
                flowState = flowState,
                onRetry = onRetry,
                onRetryAll = { searchFromTop(state.searchQuery.orEmpty()) },
                getItem = getItem,
                onClickSource = onClickSource,
                onClickItem = onClickItem,
                onLongClickItem = onLongClickItem,
            )
        }
    }
}

/** Narrows the search to the type of the entry it started from, or widens it to every type. */
@Composable
private fun EntryTypeChip(type: EntryType, selected: Boolean, onClick: () -> Unit) {
    val presentation = type.entryTypePresentation()
    FilterChip(
        label = stringResource(presentation.displayNameLabel),
        selected = selected,
        onClick = onClick,
        icon = presentation.badgeIcon,
    )
}

@Composable
internal fun GlobalSearchContent(
    items: Map<EntryCatalogueSourceInfo, GlobalSearchItemResult>,
    nothingFound: Boolean,
    offline: Boolean,
    answered: Int,
    total: Int,
    onSearchAllSources: (() -> Unit)?,
    flowState: LazyStaggeredGridState,
    onRetry: (EntryCatalogueSourceInfo) -> Unit,
    onRetryAll: () -> Unit,
    contentPadding: PaddingValues,
    getItem: @Composable (GlobalSearchItem) -> State<GlobalSearchItem>,
    onClickSource: (EntryCatalogueSourceInfo) -> Unit,
    onClickItem: (GlobalSearchItem) -> Unit,
    onLongClickItem: (GlobalSearchItem) -> Unit,
    fromSourceId: Long? = null,
    coverSize: CoverSize,
    typeBadges: Boolean,
) {
    val shown = when {
        offline -> items.filterValues {
            it is GlobalSearchItemResult.Loading ||
                (it is GlobalSearchItemResult.Success && !it.isEmpty)
        }
        nothingFound -> items.filterValues { it is GlobalSearchItemResult.Error }
        else -> items
    }
    if (offline && shown.isEmpty()) {
        SearchOfflineScreen(onRetryAll, Modifier.padding(contentPadding))
        return
    }
    if (nothingFound && shown.isEmpty()) {
        NothingFoundScreen(onSearchAllSources, Modifier.padding(contentPadding))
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
            nothingFoundHeader(onSearchAllSources)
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
                        GlobalSearchItemResult.Loading -> {
                            GlobalSearchLoadingResultItem()
                        }
                        is GlobalSearchItemResult.Success -> {
                            GlobalSearchItemCardRow(
                                coverSize = coverSize,
                                showsTypeBadge = catalogShowsTypeBadge(source.supportedEntryTypes, typeBadges),
                                titles = result.result,
                                getItem = getItem,
                                sourceItemOrientation = source.itemOrientation,
                                onClick = onClickItem,
                                onLongClick = onLongClickItem,
                            )
                        }
                        is GlobalSearchItemResult.Error -> {
                            GlobalSearchErrorResultItem(source.id, result.throwable, onRetry = { onRetry(source) })
                        }
                    }
                }
            }
        }
    }
}
