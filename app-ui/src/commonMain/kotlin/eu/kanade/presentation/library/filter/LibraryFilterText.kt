package eu.kanade.presentation.library.filter

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.library.EntryLibraryFilterAvailability
import app.katari.entry.interactions.library.EntryLibraryFilterKind
import eu.kanade.presentation.entry.selectionEntryTypePresentation
import eu.kanade.presentation.filter.filterStateLabel
import eu.kanade.tachiyomi.ui.library.LibraryFiltering
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/** What the library menu's Filter tab calls the filter. */
@Composable
internal fun EntryLibraryFilterKind.label(availability: EntryLibraryFilterAvailability): String = when (this) {
    EntryLibraryFilterKind.DOWNLOADED -> stringResource(MR.strings.label_downloaded)
    EntryLibraryFilterKind.UNCONSUMED -> {
        val types = availability.progressSummary.applicableTypes
        stringResource(types.selectionEntryTypePresentation().filterUnconsumedLabel)
    }
    EntryLibraryFilterKind.NOT_STARTED -> stringResource(MR.strings.label_not_started)
    EntryLibraryFilterKind.BOOKMARKED -> stringResource(MR.strings.action_filter_bookmarked)
    EntryLibraryFilterKind.COMPLETED -> stringResource(MR.strings.completed)
    EntryLibraryFilterKind.OUTSIDE_RELEASE_PERIOD -> stringResource(MR.strings.action_filter_interval_custom)
    EntryLibraryFilterKind.OWN_NEW_CHAPTER_CHOICE -> stringResource(MR.strings.action_filter_own_new_chapter_choice)
}

/** "Downloaded · not Completed": every filter in use, named the way the filter page names it. */
@Composable
internal fun libraryFilterSummary(filtering: LibraryFiltering): String =
    filtering.filters.mapNotNull { (kind, state) ->
        if (kind == EntryLibraryFilterKind.DOWNLOADED && filtering.downloadedOnly) {
            stringResource(MR.strings.label_downloaded_only)
        } else {
            filterStateLabel(state, kind.label(filtering.availability))
        }
    }.joinToLine()
