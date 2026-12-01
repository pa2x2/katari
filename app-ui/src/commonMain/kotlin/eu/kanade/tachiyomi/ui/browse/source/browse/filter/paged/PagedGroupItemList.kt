package eu.kanade.tachiyomi.ui.browse.source.browse.filter.paged

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import app.katari.entry.interactions.catalogue.EntryCatalogueFilterSuggestionsResult
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.source.entry.EntryFilter
import eu.kanade.tachiyomi.source.entry.EntryFilterNavigationTarget
import eu.kanade.tachiyomi.source.entry.EntryFilterPageItem
import eu.kanade.tachiyomi.source.entry.EntryFilterPageScope
import eu.kanade.tachiyomi.source.entry.EntryFilterTextInput
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun PagedGroupItemList(
    filter: EntryFilter.PagedGroup<*>,
    items: LazyPagingItems<EntryFilterPageItem>,
    listState: LazyListState,
    scope: EntryFilterPageScope,
    refreshing: Boolean,
    encodedState: String?,
    navigationTargets: List<EntryFilterNavigationTarget>,
    usesNavigationRail: Boolean,
    currentNavigationTargetId: String?,
    onRefresh: () -> Unit,
    onJump: (EntryFilterNavigationTarget) -> Unit,
    onEditItem: (EntryFilterPageItem, EntryFilter<*>, (Boolean) -> Unit) -> Unit,
    onRequestSuggestions: suspend (
        EntryFilter.Autocomplete,
        EntryFilterTextInput,
    ) -> EntryCatalogueFilterSuggestionsResult,
    modifier: Modifier,
) {
    Column(modifier) {
        if (navigationTargets.isNotEmpty() && !usesNavigationRail) {
            PagedFilterNavigationMenu(
                targets = navigationTargets,
                onJump = onJump,
            )
        }

        Row(modifier = Modifier.fillMaxSize()) {
            PullRefresh(
                refreshing = refreshing,
                enabled = items.loadState.refresh !is LoadState.Loading,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f),
            ) {
                RowList(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (items.loadState.refresh is LoadState.Loading && items.itemCount == 0) {
                        item {
                            PagedListLoadingItem()
                        }
                    } else if (items.loadState.refresh is LoadState.Error && items.itemCount == 0) {
                        item { RetryItem(onRetry = items::retry) }
                    } else if (items.itemCount == 0) {
                        item {
                            NoResults(
                                message = stringResource(
                                    if (scope == EntryFilterPageScope.SELECTED) {
                                        MR.strings.browse_filter_no_selected
                                    } else {
                                        MR.strings.no_results_found
                                    },
                                ),
                                reason = if (scope == EntryFilterPageScope.SELECTED) {
                                    EmptyReason.Nothing
                                } else {
                                    EmptyReason.NoMatch
                                },
                            )
                        }
                    }

                    items(count = items.itemCount, key = { index -> items[index]?.id ?: index }) { index ->
                        val item = items[index] ?: return@items
                        RowGroupItem(position = RowGroupPosition.of(index, items.itemCount)) {
                            ProjectedFilterItem(
                                group = filter,
                                item = item,
                                encodedState = encodedState,
                                onEditItem = onEditItem,
                                onSelectedItemUpdate = items::refresh,
                                selectedScope = scope == EntryFilterPageScope.SELECTED,
                                onRequestSuggestions = onRequestSuggestions,
                            )
                        }
                    }

                    if (items.loadState.append is LoadState.Loading) {
                        item {
                            PagedListLoadingItem()
                        }
                    } else if (items.loadState.append is LoadState.Error) {
                        item { RetryItem(onRetry = items::retry) }
                    }
                }
            }
            if (usesNavigationRail) {
                PagedFilterNavigationRail(
                    targets = navigationTargets,
                    currentTargetId = currentNavigationTargetId,
                    onJump = onJump,
                )
            }
        }
    }
}

@Composable
private fun PagedListLoadingItem() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(KatariTheme.spacing.rowInset),
        horizontalArrangement = Arrangement.Center,
    ) {
        LoadingIndicator()
    }
}

@Composable
internal fun RetryItem(onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(KatariTheme.spacing.rowInset),
        horizontalArrangement = Arrangement.Center,
    ) {
        Button(label = stringResource(MR.strings.action_retry), onClick = onRetry, style = ButtonStyle.Text)
    }
}
