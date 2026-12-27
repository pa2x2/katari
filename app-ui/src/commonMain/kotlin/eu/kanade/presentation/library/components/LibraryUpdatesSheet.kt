package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.newchapters.EntryNewChapterAction
import app.katari.entry.interactions.newchapters.EntryNewChapterSharedChoice
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.sheet.Popover
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.client.part.DataGroup
import app.katari.sync.ui.choice.DataSyncMark
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.selectionEntryTypePresentation
import eu.kanade.presentation.entry.updates.EntryRuleModeRow
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.NewChapterWorkSetups
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Sets what library updates and new chapters do for every selected entry: a choice they differ on picks none, and
 * picking one applies it to all of them. A kind of chapter work every one of them has turned off says why and can't be
 * picked. [downloadSetNote] says picking a kind of chapter work also set new chapters to download.
 */
@Composable
fun LibraryUpdatesSheet(
    entries: List<Entry>,
    updateMode: EntryRuleMode?,
    newChapters: List<EntryNewChapterSharedChoice>,
    downloadSetNote: StringResource?,
    chapterWork: (EntryChapterWorkKind) -> ChapterWorkPresentation?,
    newChapterSetups: NewChapterWorkSetups,
    onSetUpWork: (EntryChapterWorkKind) -> Unit,
    onUpdateModeSelected: (EntryRuleMode) -> Unit,
    onNewChapterModeSelected: (EntryNewChapterAction, EntryRuleMode) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val presentation = entries.map(Entry::type).selectionEntryTypePresentation()
    val missingSetups by newChapterSetups.missing.collectAsState()
    Popover(anchor = null, onDismissRequest = onDismissRequest) {
        Column {
            SheetHeader(
                title = pluralStringResource(MR.plurals.library_updates_title, entries.size, entries.size),
                titleSuffix = { DataSyncMark(DataGroup.TITLE_CHOICES, TextRole.SheetTitle) },
            )
            Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                RowGroup {
                    row(key = "update") {
                        EntryRuleModeRow(
                            title = stringResource(MR.strings.entry_updates_check_choice),
                            mode = updateMode,
                            onSelect = onUpdateModeSelected,
                        )
                    }
                    newChapters.forEach { choice ->
                        val work = (choice.action as? EntryNewChapterAction.Work)?.let {
                            chapterWork(it.kind) ?: return@forEach
                        }
                        val title = work?.newChaptersTitle ?: presentation.downloadNewChildrenLabel
                        val turnedOffNote = work?.turnedOffForEntries?.takeIf { choice.turnedOff }
                        val note = turnedOffNote
                            ?: downloadSetNote?.takeIf { choice.action == EntryNewChapterAction.Download }
                        row(key = choice.action.id) {
                            EntryRuleModeRow(
                                title = stringResource(title),
                                mode = choice.mode,
                                onSelect = { onNewChapterModeSelected(choice.action, it) },
                                supportingText = note?.let { stringResource(it) },
                                enabled = turnedOffNote == null,
                            )
                        }
                        val kind = work?.feature?.kind
                        if (kind != null && kind in missingSetups) {
                            row(key = "${kind.id}-setup") {
                                newChapterSetups.MissingRow(kind, onSetUp = { onSetUpWork(kind) })
                            }
                        }
                    }
                }
                if (updateMode == null || newChapters.any { it.mode == null }) {
                    RowGroupNote(
                        pluralStringResource(MR.plurals.library_updates_choices_note, entries.size, entries.size),
                    )
                }
                RowGroupGap()
            }
        }
        newChapterSetups.Overlay()
    }
}
