package eu.kanade.presentation.library.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SelectRow
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.SortRow
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.ui.choice.MenuSyncHeader
import eu.kanade.tachiyomi.ui.library.LibrarySettingsViewModel
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.effectiveLibrarySort
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Composable
internal fun LibrarySortPage(
    category: Category?,
    viewModel: LibrarySettingsViewModel,
    progressSummaryAvailable: Boolean,
) {
    val globalSort by viewModel.libraryPreferences.sortingMode.collectAsState()
    val currentSort = category.effectiveLibrarySort(globalSort)
    val sortingMode = currentSort.type
    val sortDescending = !currentSort.isAscending

    val options = remember(progressSummaryAvailable) {
        listOfNotNull(
            LibrarySort.Type.Alphabetical,
            LibrarySort.Type.TotalChapters.takeIf { progressSummaryAvailable },
            LibrarySort.Type.LastRead.takeIf { progressSummaryAvailable },
            LibrarySort.Type.LastUpdate,
            LibrarySort.Type.UnreadCount.takeIf { progressSummaryAvailable },
            LibrarySort.Type.LatestChapter,
            LibrarySort.Type.ChapterFetchDate,
            LibrarySort.Type.DateAdded,
            LibrarySort.Type.Rating,
            LibrarySort.Type.Random,
        ).map { it.label to it }
    }

    MenuSyncHeader(MenuSettings.LIBRARY_SORT)
    RowGroup {
        options.forEach { (titleRes, mode) ->
            row(key = mode) {
                if (mode == LibrarySort.Type.Random) {
                    SettingsRow(
                        title = stringResource(titleRes),
                        leading = {
                            if (sortingMode == LibrarySort.Type.Random) {
                                Icon(
                                    MaterialSymbols.Rounded.Refresh,
                                    contentDescription = null,
                                    tone = ContentTone.Primary,
                                )
                            } else {
                                Spacer(Modifier.size(KatariTheme.sizes.icon))
                            }
                        },
                        onClick = {
                            viewModel.setSort(category, mode, LibrarySort.Direction.Ascending)
                        },
                    )
                } else {
                    SortRow(
                        title = stringResource(titleRes),
                        descending = sortDescending.takeIf { sortingMode == mode },
                        onClick = {
                            val isTogglingDirection = sortingMode == mode
                            val direction = when {
                                isTogglingDirection -> if (sortDescending) {
                                    LibrarySort.Direction.Ascending
                                } else {
                                    LibrarySort.Direction.Descending
                                }
                                else -> if (sortDescending) {
                                    LibrarySort.Direction.Descending
                                } else {
                                    LibrarySort.Direction.Ascending
                                }
                            }
                            viewModel.setSort(category, mode, direction)
                        },
                    )
                }
            }
        }
        if (sortingMode == LibrarySort.Type.Random) {
            row(key = "reshuffle") {
                val reshuffles = LibrarySort.reshuffles
                SelectRow(
                    label = stringResource(MR.strings.library_reshuffle),
                    options = reshuffles.map { stringResource(it.label) },
                    selectedIndex = reshuffles.indexOf(currentSort.reshuffle),
                    onSelect = { index -> viewModel.setReshuffle(category, reshuffles[index]) },
                )
            }
        }
    }
}
