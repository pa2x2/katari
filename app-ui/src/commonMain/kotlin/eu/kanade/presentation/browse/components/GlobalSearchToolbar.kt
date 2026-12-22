package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.presentation.kit.chip.ChipRow
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.control.ConnectedToggleGroup
import app.katari.presentation.kit.navigation.AppBarExtension
import app.katari.presentation.kit.navigation.SearchToolbar
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun GlobalSearchToolbar(
    searchQuery: String?,
    navigateUp: () -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    hideSourceFilter: Boolean,
    sourceFilter: SourceFilter,
    onChangeSearchFilter: (SourceFilter) -> Unit,
    onlyShowHasResults: Boolean,
    onToggleResults: () -> Unit,
    entryTypeChip: (@Composable () -> Unit)?,
) {
    Column {
        SearchToolbar(
            searchQuery = searchQuery,
            onChangeSearchQuery = onChangeSearchQuery,
            onSearch = onSearch,
            onClickCloseSearch = navigateUp,
            navigateUp = navigateUp,
        )

        AppBarExtension {
            ChipRow(
                wrap = false,
                modifier = Modifier.padding(top = KatariTheme.spacing.xs, bottom = KatariTheme.spacing.s),
            ) {
                // TODO: make this UX better; it only applies when triggering a new search
                if (!hideSourceFilter) {
                    ConnectedToggleGroup(
                        options = listOf(SourceFilter.PinnedOnly, SourceFilter.All),
                        selected = { it == sourceFilter },
                        onClick = onChangeSearchFilter,
                        label = {
                            when (it) {
                                SourceFilter.PinnedOnly -> stringResource(MR.strings.pinned_sources)
                                SourceFilter.All -> stringResource(MR.strings.all)
                            }
                        },
                    )
                }

                entryTypeChip?.invoke()

                FilterChip(
                    label = stringResource(MR.strings.has_results),
                    selected = onlyShowHasResults,
                    onClick = onToggleResults,
                    icon = MaterialSymbols.Rounded.FilterList,
                )
            }
        }
    }
}
