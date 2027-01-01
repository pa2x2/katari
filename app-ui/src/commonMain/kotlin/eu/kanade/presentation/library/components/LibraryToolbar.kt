package eu.kanade.presentation.library.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Deselect
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.icons.materialsymbols.rounded.SelectAll
import app.katari.icons.materialsymbols.rounded.Shuffle
import app.katari.icons.materialsymbols.rounded.Sync
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.SearchAppBar
import app.katari.presentation.kit.refresh.refreshAppBarAction
import app.katari.presentation.kit.theme.ContentTone
import app.katari.profiles.ui.switcher.ActiveProfileButton
import kotlinx.collections.immutable.toPersistentList
import tachiyomi.domain.library.model.LibraryGrouping
import tachiyomi.domain.library.model.LibraryGroupingDimension
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun LibraryToolbar(
    hasActiveFilters: Boolean,
    selectedCount: Int,
    title: LibraryToolbarTitle,
    currentGrouping: LibraryGrouping,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
    onClickFilter: () -> Unit,
    displayAction: AppBar.Action,
    onClickRefresh: (() -> Unit)?,
    onClickGlobalUpdate: (() -> Unit)?,
    onClickOpenRandomEntry: () -> Unit,
    syncAction: AppBar.Action?,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
) = when {
    selectedCount > 0 -> LibrarySelectionToolbar(
        selectedCount = selectedCount,
        onClickUnselectAll = onClickUnselectAll,
        onClickSelectAll = onClickSelectAll,
        onClickInvertSelection = onClickInvertSelection,
    )
    else -> LibraryRegularToolbar(
        title = title,
        hasFilters = hasActiveFilters,
        currentGrouping = currentGrouping,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        onClickFilter = onClickFilter,
        displayAction = displayAction,
        onClickRefresh = onClickRefresh,
        onClickGlobalUpdate = onClickGlobalUpdate,
        onClickOpenRandomEntry = onClickOpenRandomEntry,
        syncAction = syncAction,
    )
}

@Composable
private fun LibraryRegularToolbar(
    title: LibraryToolbarTitle,
    hasFilters: Boolean,
    currentGrouping: LibraryGrouping,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    onClickFilter: () -> Unit,
    displayAction: AppBar.Action,
    onClickRefresh: (() -> Unit)?,
    onClickGlobalUpdate: (() -> Unit)?,
    onClickOpenRandomEntry: () -> Unit,
    syncAction: AppBar.Action?,
) {
    val updateCurrentGroupTitle = when (currentGrouping.dimensions.singleOrNull()) {
        LibraryGroupingDimension.Category -> stringResource(MR.strings.action_update_category)
        LibraryGroupingDimension.EntryType -> stringResource(MR.strings.action_update_type)
        LibraryGroupingDimension.Source -> stringResource(MR.strings.action_update_extension)
        null -> if (currentGrouping.dimensions.isEmpty()) {
            stringResource(MR.strings.action_update_library)
        } else {
            stringResource(MR.strings.action_update_group)
        }
    }
    val placeholder = title.page?.let { stringResource(MR.strings.search_hint_named, it) }
        ?: stringResource(MR.strings.library_search_hint)
    SearchAppBar(
        title = title.page ?: stringResource(MR.strings.label_library),
        searchQuery = searchQuery,
        onChangeSearchQuery = onSearchQueryChange,
        placeholderText = title.numberOfEntries?.let { joinToLine(placeholder, it.toString()) }
            ?: placeholder,
        actions = {
            val filterTone = if (hasFilters) ContentTone.Active else ContentTone.Inherit
            AppBarActions(
                buildList<AppBar.AppBarAction> {
                    syncAction?.let(::add)
                    add(
                        AppBar.Action(
                            title = stringResource(MR.strings.action_filter),
                            icon = MaterialSymbols.Rounded.FilterList,
                            tone = filterTone,
                            onClick = onClickFilter,
                        ),
                    )
                    add(displayAction)
                    onClickRefresh?.let {
                        add(refreshAppBarAction(onClick = it, title = updateCurrentGroupTitle))
                    }
                    // An ungrouped library shows everything on one page, which the refresh icon already updates.
                    if (currentGrouping.dimensions.isNotEmpty()) {
                        onClickGlobalUpdate?.let {
                            add(
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_update_entire_library),
                                    onClick = it,
                                    icon = MaterialSymbols.Rounded.Sync,
                                ),
                            )
                        }
                    }
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_open_random_manga),
                            onClick = onClickOpenRandomEntry,
                            icon = MaterialSymbols.Rounded.Shuffle,
                        ),
                    )
                }.toPersistentList(),
            )
            ActiveProfileButton()
        },
    )
}

@Composable
private fun LibrarySelectionToolbar(
    selectedCount: Int,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
) {
    AppBar(
        titleContent = { Text(text = stringResource(MR.strings.selected_count, selectedCount)) },
        actions = {
            AppBarActions(
                listOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_all),
                        icon = MaterialSymbols.Rounded.SelectAll,
                        onClick = onClickSelectAll,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_inverse),
                        icon = MaterialSymbols.Rounded.Deselect,
                        onClick = onClickInvertSelection,
                    ),
                ),
            )
        },
        isActionMode = true,
        onCancelActionMode = onClickUnselectAll,
    )
}

/** [page] names the open page while the library shows one at a time, and is null while its category tabs show. */
@Immutable
data class LibraryToolbarTitle(
    val page: String?,
    val numberOfEntries: Int? = null,
)
