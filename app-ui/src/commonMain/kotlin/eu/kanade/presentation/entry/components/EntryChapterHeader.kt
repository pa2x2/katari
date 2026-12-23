package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.interactions.presentation.EntryTypePresentation
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.entry.chapters.EntryMergeVersion
import tachiyomi.domain.entry.model.EntryLanguages
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun EntryChapterHeader(
    enabled: Boolean,
    entryType: EntryType,
    chapterCount: Int?,
    /** The chapters there are with the list's filters off, which the heading adds while they hide some. */
    chapterCountBeforeFilters: Int,
    /** Older chapters are still loading, so [chapterCount] is only those listed so far. */
    chapterCountSoFar: Boolean,
    missingChapterCount: Int,
    unreadCount: Int,
    /** Expected time to finish the [unreadCount] chapters; null when there's too little to estimate from. */
    catchUpMillis: Long?,
    languages: EntryLanguages,
    onLanguagesClick: () -> Unit,
    /** The chapters left out for their scanlators, which [onHiddenClick] opens the choice of. */
    hiddenCount: Int,
    onHiddenClick: () -> Unit,
    /** The titles of a versions merge, empty for any other entry. */
    versions: List<EntryMergeVersion>,
    versionsExpanded: Boolean,
    onToggleVersions: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val presentation = entryType.entryTypePresentation()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressable(
                enabled = enabled,
                onClick = onClick,
            )
            // The same space below as a row group header leaves above the card it names.
            .padding(
                start = KatariTheme.spacing.contentInset,
                end = KatariTheme.spacing.contentInset,
                top = KatariTheme.spacing.xs,
                bottom = KatariTheme.spacing.s,
            ),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        ) {
            Text(
                text = when {
                    chapterCount == null -> stringResource(presentation.childListTitle)
                    chapterCountSoFar -> stringResource(
                        MR.strings.entry_child_count_so_far,
                        presentation.childCount(chapterCount, chapterCountBeforeFilters),
                    )
                    else -> presentation.childCount(chapterCount, chapterCountBeforeFilters)
                },
                role = TextRole.SectionTitle,
            )

            if (unreadCount > 0) {
                val formatDuration = rememberStatisticsDurationFormatter()
                val unconsumedLabel = stringResource(presentation.filterUnconsumedLabel)
                Text(
                    text = if (catchUpMillis != null) {
                        stringResource(
                            MR.strings.entry_catch_up_estimate,
                            unconsumedLabel,
                            unreadCount,
                            formatDuration(catchUpMillis),
                        )
                    } else {
                        stringResource(MR.strings.name_value, unconsumedLabel, unreadCount)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    role = TextRole.Supporting,
                )
            }

            if (languages.hidden.isNotEmpty()) {
                ChapterLanguagesLink(languages, onClick = { if (enabled) onLanguagesClick() })
            }

            if (hiddenCount > 0) {
                ChapterHeaderLink(
                    text = pluralStringResource(presentation.hiddenChildCountPlural, count = hiddenCount, hiddenCount),
                    onClick = { if (enabled) onHiddenClick() },
                )
            }

            MissingChaptersWarning(missingChapterCount, entryType)
        }
        if (versions.isNotEmpty()) MergeVersionsToggle(versions, versionsExpanded, onToggleVersions)
    }
}

/** "132 chapters", or "12 of 132 chapters" while only [shown] of [all] are listed. */
@Composable
private fun EntryTypePresentation.childCount(shown: Int, all: Int): String {
    if (shown >= all) return pluralStringResource(childCountPlural, count = shown, shown)
    return pluralStringResource(childCountPlural, count = all, stringResource(MR.strings.amount_of_total, shown, all))
}

@Composable
private fun MissingChaptersWarning(count: Int, entryType: EntryType) {
    if (count == 0) {
        return
    }

    Text(
        text = pluralStringResource(entryType.entryTypePresentation().missingChildCountPlural, count = count, count),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        role = TextRole.Supporting,
        tone = ContentTone.Error,
    )
}
