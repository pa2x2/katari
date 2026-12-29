package eu.kanade.presentation.entry.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Explore
import app.katari.icons.materialsymbols.rounded.Timer
import app.katari.presentation.kit.content.FactLines
import app.katari.presentation.kit.content.FigureGrid
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.entry.components.EntryNotesSection
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.statistics.entry.EntryActivitySummary
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What an entry is about: its whole title where the page's heading cuts it ([titleCut]), the person's notes, its
 * description, genres and [preview], then a card for each kind of thing its source says about it, and last what opens
 * something, such as related entries. A part with nothing to say is left out. [onSearch] looks for a genre or a fact
 * where the person came from.
 */
@Composable
internal fun EntryAbout(
    entry: Entry,
    titleCut: Boolean,
    activity: EntryActivitySummary?,
    onSearch: (String) -> Unit,
    onCopy: (String) -> Unit,
    onEditNotes: () -> Unit,
    onRelatedEntriesClicked: (() -> Unit)?,
    onActivityClicked: () -> Unit,
    modifier: Modifier = Modifier,
    preview: (@Composable () -> Unit)? = null,
) {
    val description = entry.description?.takeIf(String::isNotBlank)
    val genres = entry.genre.orEmpty()
    val numbers = entryNumbers(entry)
    val facts = entryFacts(entry)
    val opensSomething = onRelatedEntriesClicked != null || activity != null
    Column(modifier.padding(top = KatariTheme.spacing.s)) {
        val textPadding = Modifier.padding(horizontal = KatariTheme.spacing.contentInset)
        if (titleCut) {
            Text(
                text = entry.displayTitle,
                role = TextRole.SectionTitle,
                modifier = textPadding.padding(bottom = KatariTheme.spacing.s),
            )
        }
        EntryNotesSection(content = entry.notes, onEditNotes = onEditNotes, modifier = textPadding)
        if (description != null) {
            EntryDescription(description, textPadding)
        } else if (listOf(genres, numbers, facts, entry.links).all { it.isEmpty() } && !opensSomething) {
            RowGroupNote(stringResource(MR.strings.description_placeholder))
        }
        if (genres.isNotEmpty()) {
            EntryTags(tags = genres, onTagSearch = onSearch, onCopyTagToClipboard = onCopy)
        }
        preview?.invoke()
        if (numbers.isNotEmpty()) {
            RowGroupGap()
            RowGroup {
                row { ControlRow { FigureGrid(numbers) } }
            }
        }
        if (facts.isNotEmpty()) {
            RowGroupGap()
            RowGroup {
                row {
                    ControlRow {
                        FactLines(facts) { fact -> SearchAndCopyItems(fact.value, onSearch, onCopy) }
                    }
                }
            }
        }
        if (entry.links.isNotEmpty()) {
            RowGroupGap()
            EntryLinks(entry.links, onCopy)
        }
        if (opensSomething) {
            RowGroupGap()
            OpeningRows(onRelatedEntriesClicked, activity, onActivityClicked)
        }
    }
}

@Composable
private fun OpeningRows(
    onRelatedEntriesClicked: (() -> Unit)?,
    activity: EntryActivitySummary?,
    onActivityClicked: () -> Unit,
) {
    val formatDuration = rememberStatisticsDurationFormatter()
    RowGroup {
        if (onRelatedEntriesClicked != null) {
            row(key = "related") {
                SettingsRow(
                    title = stringResource(MR.strings.related_entries),
                    icon = MaterialSymbols.Rounded.Explore,
                    onClick = onRelatedEntriesClicked,
                    opensPage = true,
                )
            }
        }
        if (activity != null) {
            row(key = "activity") {
                SettingsRow(
                    title = stringResource(MR.strings.statistics_time_spent),
                    icon = MaterialSymbols.Rounded.Timer,
                    trailing = {
                        Text(
                            text = formatDuration(activity.totalDurationMillis),
                            role = TextRole.Body,
                            tone = ContentTone.Secondary,
                        )
                    },
                    onClick = onActivityClicked,
                    opensPage = true,
                )
            }
        }
    }
}
