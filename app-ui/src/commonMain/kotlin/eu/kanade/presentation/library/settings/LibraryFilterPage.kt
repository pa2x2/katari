package eu.kanade.presentation.library.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import app.katari.entry.interactions.library.EntryLibraryFilterAvailability
import app.katari.entry.interactions.library.EntryLibraryFilterKind
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.TriStateRow
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.ui.choice.MenuSyncHeader
import eu.kanade.presentation.library.filter.label
import eu.kanade.tachiyomi.ui.library.LibrarySettingsViewModel
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.presentation.core.util.collectAsState

@Composable
internal fun LibraryFilterPage(
    viewModel: LibrarySettingsViewModel,
    filterAvailability: EntryLibraryFilterAvailability,
) {
    val updateSkipRules by viewModel.libraryPreferences.updateSkipRules.collectAsState()
    MenuSyncHeader(MenuSettings.LIBRARY_FILTERS)
    RowGroup {
        row {
            val filterDownloaded by viewModel.libraryPreferences.filterDownloaded.collectAsState()
            val downloadedOnly by viewModel.libraryPreferences.downloadedOnly.collectAsState()
            TriStateRow(
                title = EntryLibraryFilterKind.DOWNLOADED.label(filterAvailability),
                state = if (downloadedOnly) {
                    TriState.ENABLED_IS
                } else {
                    filterDownloaded
                },
                enabled = !downloadedOnly,
                onStateChange = { viewModel.toggleFilter(LibraryPreferences::filterDownloaded) },
            )
        }
        if (filterAvailability.progressSummary.isAvailable) {
            row {
                val filterUnread by viewModel.libraryPreferences.filterUnread.collectAsState()
                TriStateRow(
                    title = EntryLibraryFilterKind.UNCONSUMED.label(filterAvailability),
                    state = filterUnread,
                    onStateChange = { viewModel.toggleFilter(LibraryPreferences::filterUnread) },
                )
            }
            row {
                val filterNotStarted by viewModel.libraryPreferences.filterNotStarted.collectAsState()
                TriStateRow(
                    title = EntryLibraryFilterKind.NOT_STARTED.label(filterAvailability),
                    state = filterNotStarted,
                    onStateChange = { viewModel.toggleFilter(LibraryPreferences::filterNotStarted) },
                )
            }
        }
        if (filterAvailability.bookmarking.isAvailable) {
            row {
                val filterBookmarked by viewModel.libraryPreferences.filterBookmarked.collectAsState()
                TriStateRow(
                    title = EntryLibraryFilterKind.BOOKMARKED.label(filterAvailability),
                    state = filterBookmarked,
                    onStateChange = { viewModel.toggleFilter(LibraryPreferences::filterBookmarked) },
                )
            }
        }
        row {
            val filterCompleted by viewModel.libraryPreferences.filterCompleted.collectAsState()
            TriStateRow(
                title = EntryLibraryFilterKind.COMPLETED.label(filterAvailability),
                state = filterCompleted,
                onStateChange = { viewModel.toggleFilter(LibraryPreferences::filterCompleted) },
            )
        }
        if (
            viewModel.releasePeriodFilter.isOffered &&
            filterAvailability.outsideReleasePeriod.isAvailable &&
            LibraryPreferences.SKIP_OUTSIDE_RELEASE_PERIOD in updateSkipRules
        ) {
            row {
                val filterIntervalCustom by viewModel.libraryPreferences.filterIntervalCustom.collectAsState()
                TriStateRow(
                    title = EntryLibraryFilterKind.OUTSIDE_RELEASE_PERIOD.label(filterAvailability),
                    state = filterIntervalCustom,
                    onStateChange = { viewModel.toggleFilter(LibraryPreferences::filterIntervalCustom) },
                )
            }
        }
        row {
            val filterOwnNewChapterChoice by viewModel.libraryPreferences.filterOwnNewChapterChoice.collectAsState()
            TriStateRow(
                title = EntryLibraryFilterKind.OWN_NEW_CHAPTER_CHOICE.label(filterAvailability),
                state = filterOwnNewChapterChoice,
                onStateChange = { viewModel.toggleFilter(LibraryPreferences::filterOwnNewChapterChoice) },
            )
        }
    }
}
