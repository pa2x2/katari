package eu.kanade.presentation.entry.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.newchapters.EntryNewChapterAction
import app.katari.entry.interactions.newchapters.EntryNewChapters
import app.katari.entry.ui.library.visualName
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.PauseCircle
import app.katari.library.update.planning.NextAutomaticCheck
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.sheet.Popover
import app.katari.presentation.kit.sheet.PopoverAnchor
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.client.part.DataGroup
import app.katari.sync.ui.choice.DataSyncMark
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.library.update.labelRes
import eu.kanade.presentation.library.update.sourcePauseEndText
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.source.entry.EntryUpdateStrategy
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.NewChapterWorkSetups
import eu.kanade.tachiyomi.ui.entry.updates.EntryUpdatesViewModel
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.nextupdate.ExpectedRelease
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.domain.library.update.model.EntryUpdateDecisionReason
import tachiyomi.domain.library.update.model.EntryUpdateOutcome
import tachiyomi.domain.library.update.model.EntryUpdateStatus
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * How library updates treat one entry: when they check it next, its mode, why the latest update did what it did, which
 * of its sources are paused, what happens to its new chapters, and its release estimate; beside the entry's updates button at [anchor].
 * Refreshing from the entry's own screen always checks it, so none of this affects that.
 */
@Composable
fun EntryUpdatesPopover(
    anchor: PopoverAnchor?,
    entry: Entry,
    mode: EntryRuleMode,
    status: EntryUpdateStatus?,
    categories: Map<Long, Category>,
    pausedSources: List<EntryUpdatesViewModel.PausedSource>,
    nextCheck: NextAutomaticCheck?,
    expectedRelease: ExpectedRelease?,
    newChapters: EntryNewChapters?,
    downloadSetNote: StringResource?,
    chapterWork: (EntryChapterWorkKind) -> ChapterWorkPresentation?,
    newChapterSetups: NewChapterWorkSetups,
    onSetUpWork: (EntryChapterWorkKind) -> Unit,
    onModeSelected: (EntryRuleMode) -> Unit,
    onNewChapterModeSelected: (EntryNewChapterAction, EntryRuleMode) -> Unit,
    onResumeSource: (Long) -> Unit,
    onNextCheckClicked: () -> Unit,
    onReleaseEstimateClicked: (() -> Unit)?,
    onDismissRequest: () -> Unit,
) {
    Popover(anchor = anchor, onDismissRequest = onDismissRequest) {
        Column {
            SheetHeader(
                title = stringResource(MR.strings.entry_updates_title),
                titleSuffix = { DataSyncMark(DataGroup.TITLE_CHOICES, TextRole.SheetTitle) },
            )
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = KatariTheme.spacing.s),
                verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
            ) {
                if (nextCheck != null) {
                    RowGroup {
                        row { EntryNextCheckRow(nextCheck, expectedRelease, onNextCheckClicked) }
                    }
                }
                if (mode == EntryRuleMode.FOLLOW_RULES) {
                    NoticeCard(text = decisionText(status, categories), tone = NoticeTone.Info)
                    // Always check overrides a paused source, so the pause only matters while the entry follows the rules.
                    pausedSources.forEach { source ->
                        NoticeCard(
                            text = pausedSourceText(source),
                            tone = NoticeTone.Info,
                            icon = MaterialSymbols.Rounded.PauseCircle,
                            actionLabel = stringResource(MR.strings.action_resume),
                            onAction = { onResumeSource(source.id) },
                        )
                    }
                }
                if (entry.updateStrategy == EntryUpdateStrategy.ONLY_FETCH_ONCE) {
                    NoticeCard(text = stringResource(MR.strings.entry_updates_fetch_once), tone = NoticeTone.Info)
                }
                RowGroup {
                    EntryRuleMode.entries.forEach { option ->
                        row(key = option) {
                            ChoiceRow(
                                title = stringResource(option.titleRes),
                                selected = option == mode,
                                onClick = { onModeSelected(option) },
                                subtitle = option.summaryRes?.let { stringResource(it) },
                            )
                        }
                    }
                }
                if (newChapters != null) {
                    EntryNewChaptersGroup(
                        entry = entry,
                        newChapters = newChapters,
                        categories = categories,
                        downloadSetNote = downloadSetNote,
                        chapterWork = chapterWork,
                        setups = newChapterSetups,
                        onModeSelected = onNewChapterModeSelected,
                        onSetUpWork = onSetUpWork,
                    )
                }
                val releaseEstimate = entryReleaseEstimateText(expectedRelease, entry.type)
                if (onReleaseEstimateClicked != null) {
                    RowGroupGap()
                    RowGroup {
                        row {
                            SettingsRow(
                                title = stringResource(MR.strings.entry_updates_release_estimate),
                                subtitle = releaseEstimate,
                                onClick = onReleaseEstimateClicked,
                            )
                        }
                    }
                } else {
                    RowGroupNote(releaseEstimate)
                }
            }
        }
        newChapterSetups.Overlay()
    }
}

@Composable
private fun pausedSourceText(source: EntryUpdatesViewModel.PausedSource): String = if (source.until == null) {
    stringResource(MR.strings.entry_updates_source_paused, source.name)
} else {
    stringResource(MR.strings.entry_updates_source_paused_until, source.name, sourcePauseEndText(source.until))
}

private val EntryRuleMode.titleRes
    get() = when (this) {
        EntryRuleMode.FOLLOW_RULES -> MR.strings.entry_updates_mode_follow
        EntryRuleMode.ALWAYS -> MR.strings.entry_updates_mode_always
        EntryRuleMode.NEVER -> MR.strings.entry_updates_mode_never
    }

private val EntryRuleMode.summaryRes
    get() = when (this) {
        EntryRuleMode.FOLLOW_RULES -> MR.strings.entry_updates_mode_follow_summary
        EntryRuleMode.ALWAYS -> null
        EntryRuleMode.NEVER -> MR.strings.entry_updates_mode_never_summary
    }

/** Names the step that decided the latest update, including the category whose switch or rules it was. */
@Composable
private fun decisionText(status: EntryUpdateStatus?, categories: Map<Long, Category>): String {
    if (status == null) return stringResource(MR.strings.entry_updates_why_none)
    val category = status.reasonCategoryId?.let(categories::get)?.visualName
    val reason = status.reason
    return when (status.outcome) {
        EntryUpdateOutcome.SKIPPED -> if (reason != null && category != null) {
            stringResource(MR.strings.entry_updates_why_skipped_category, stringResource(reason.labelRes), category)
        } else {
            stringResource(
                MR.strings.entry_updates_why_not_checked,
                reason?.let { stringResource(it.labelRes) }.orEmpty(),
            )
        }
        EntryUpdateOutcome.NOT_CHECKED -> if (reason == EntryUpdateDecisionReason.CATEGORY_OFF && category != null) {
            stringResource(MR.strings.entry_updates_why_category_off, category)
        } else {
            stringResource(
                MR.strings.entry_updates_why_not_checked,
                reason?.let { stringResource(it.labelRes) }.orEmpty(),
            )
        }
        EntryUpdateOutcome.FAILED -> stringResource(
            MR.strings.entry_updates_why_failed,
            pluralStringResource(
                MR.plurals.library_update_report_failed_in_a_row,
                status.consecutiveFailures,
                status.error ?: stringResource(MR.strings.unknown_error),
                status.consecutiveFailures,
            ),
        )
        EntryUpdateOutcome.NEW_CHAPTERS, EntryUpdateOutcome.NO_CHANGES -> stringResource(
            MR.strings.entry_updates_why_checked,
            relativeTimeSpanString(status.lastCheckedAt ?: status.decidedAt),
        )
    }
}
