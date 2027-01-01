package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.FilterListOff
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.NoResults
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.filter.filterStateLabel
import eu.kanade.tachiyomi.ui.entry.EntryViewModel
import eu.kanade.tachiyomi.ui.entry.chapters.ChapterListEmptiedBy
import tachiyomi.domain.entry.service.EntryChapterFilters
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/** What brings back the chapters an entry's list hides, by what hides them. */
class EntryChapterFilterResets(
    val onClearFilters: () -> Unit,
    val onTurnOffDownloadedOnly: () -> Unit,
    val onShowEveryGroupAndLanguage: () -> Unit,
)

/** Stands in an entry's chapter list while the filters hide every chapter: names them and offers to undo them. */
@Composable
internal fun EntryChaptersFilteredOut(
    state: EntryViewModel.State.Success,
    emptiedBy: ChapterListEmptiedBy,
    resets: EntryChapterFilterResets,
) {
    val hiding = when (emptiedBy) {
        ChapterListEmptiedBy.DownloadedOnly -> stringResource(MR.strings.label_downloaded_only)
        ChapterListEmptiedBy.Filters -> chapterFilterSummary(state)
        ChapterListEmptiedBy.GroupsOrLanguages -> hiddenGroupsSummary(state)
    }
    NoResults(
        message = stringResource(state.entry.type.entryTypePresentation().noChildrenMatchLabel, hiding),
        actions = listOf(
            EmptyScreenAction(
                stringRes = if (emptiedBy == ChapterListEmptiedBy.DownloadedOnly) {
                    MR.strings.action_turn_off_downloaded_only
                } else {
                    MR.strings.action_clear_filters
                },
                icon = MaterialSymbols.Rounded.FilterListOff,
                onClick = when (emptiedBy) {
                    ChapterListEmptiedBy.DownloadedOnly -> resets.onTurnOffDownloadedOnly
                    ChapterListEmptiedBy.Filters -> resets.onClearFilters
                    ChapterListEmptiedBy.GroupsOrLanguages -> resets.onShowEveryGroupAndLanguage
                },
            ),
        ),
    )
}

/** "Unread · not Downloaded": every filter in use, named the way the filter sheet names it. */
@Composable
private fun chapterFilterSummary(state: EntryViewModel.State.Success): String {
    val filters = EntryChapterFilters(state.entry, state.downloadedOnly)
    val presentation = state.entry.type.entryTypePresentation()
    return listOf(
        filters.downloaded to MR.strings.label_downloaded,
        filters.unread to presentation.filterUnconsumedLabel,
        filters.bookmarked to MR.strings.action_filter_bookmarked,
        filters.filler to presentation.fillerChildLabel,
        filters.locked to MR.strings.action_filter_locked,
    ).mapNotNull { (filter, label) -> filterStateLabel(filter, stringResource(label)) }.joinToLine()
}

@Composable
private fun hiddenGroupsSummary(state: EntryViewModel.State.Success): String = listOfNotNull(
    state.entry.type.entryTypePresentation().scanlatorLabel.takeIf { state.hiddenScanlatorCount > 0 },
    MR.strings.languages.takeIf { state.languages.hidden.isNotEmpty() },
).map { stringResource(it) }.joinToLine()
