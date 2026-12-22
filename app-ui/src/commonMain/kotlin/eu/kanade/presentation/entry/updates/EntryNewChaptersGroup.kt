package eu.kanade.presentation.entry.updates

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.newchapters.EntryAutomaticDownloadRule
import app.katari.entry.interactions.newchapters.EntryNewChapterAction
import app.katari.entry.interactions.newchapters.EntryNewChapters
import app.katari.entry.interactions.newchapters.statusLabel
import app.katari.entry.interactions.newchapters.statusWarns
import app.katari.presentation.core.library.visualName
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.theme.ContentTone
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What happens to [entry]'s new chapters: whether they download, then each kind of [chapterWork] that has a row there,
 * each chosen by the entry or left to the library's rules, with what the choice leads to now. [downloadSetNote] says
 * the download choice was just set to always for a kind of work, in place of its status.
 */
@Composable
internal fun EntryNewChaptersGroup(
    entry: Entry,
    newChapters: EntryNewChapters,
    categories: Map<Long, Category>,
    downloadSetNote: StringResource?,
    chapterWork: (EntryChapterWorkKind) -> ChapterWorkPresentation?,
    onModeSelected: (EntryNewChapterAction, EntryRuleMode) -> Unit,
) {
    val presentation = entry.type.entryTypePresentation()
    RowGroupHeader(stringResource(presentation.newChildrenHeaderLabel))
    RowGroup {
        row(key = EntryNewChapterAction.Download.id) {
            EntryRuleModeRow(
                title = stringResource(presentation.downloadNewChildrenLabel),
                mode = newChapters.download.mode,
                onSelect = { onModeSelected(EntryNewChapterAction.Download, it) },
                supportingText = downloadSetNote?.let { stringResource(it) }
                    ?: downloadRuleText(newChapters.download.rule, categories),
            )
        }
        newChapters.work.forEach { work ->
            val presentation = chapterWork(work.kind) ?: return@forEach
            val turnedOffNote = presentation.turnedOffForEntry?.takeIf { work.turnedOff }
            row(key = work.kind.id) {
                EntryRuleModeRow(
                    title = stringResource(presentation.newChaptersTitle),
                    mode = work.mode,
                    onSelect = { onModeSelected(EntryNewChapterAction.Work(work.kind), it) },
                    supportingText = stringResource(turnedOffNote ?: work.statusLabel),
                    supportingTone = if (work.statusWarns) ContentTone.Warning else ContentTone.Secondary,
                    enabled = turnedOffNote == null,
                )
            }
        }
    }
}

@Composable
private fun downloadRuleText(rule: EntryAutomaticDownloadRule, categories: Map<Long, Category>): String = when (rule) {
    EntryAutomaticDownloadRule.NotInLibrary -> stringResource(MR.strings.entry_download_new_not_in_library)
    EntryAutomaticDownloadRule.EntryAlways -> stringResource(MR.strings.entry_download_new_always)
    EntryAutomaticDownloadRule.EntryNever -> stringResource(MR.strings.entry_download_new_never)
    EntryAutomaticDownloadRule.SwitchedOff -> stringResource(MR.strings.entry_download_new_switched_off)
    EntryAutomaticDownloadRule.AllCategories -> stringResource(MR.strings.entry_download_new_all)
    EntryAutomaticDownloadRule.NotIncluded -> stringResource(MR.strings.entry_download_new_not_included)
    is EntryAutomaticDownloadRule.CategoryIncluded ->
        stringResource(MR.strings.entry_download_new_included, categoryName(rule.categoryId, categories))
    is EntryAutomaticDownloadRule.CategoryExcluded ->
        stringResource(MR.strings.entry_download_new_excluded, categoryName(rule.categoryId, categories))
}

@Composable
private fun categoryName(id: Long, categories: Map<Long, Category>): String =
    categories[id]?.visualName ?: stringResource(MR.strings.label_default)
