package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.newchapters.EntryNewChapterAction
import app.katari.entry.interactions.newchapters.EntryNewChapterSharedChoice
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.sheet.Popover
import app.katari.presentation.kit.sheet.SheetHeader
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.selectionEntryTypePresentation
import eu.kanade.presentation.entry.updates.EntryRuleModeRow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Sets what library updates and new chapters do for every selected entry: a choice they differ on picks none, and
 * picking one applies it to all of them. [downloadSetNote] says picking a kind of chapter work also set new chapters to
 * download.
 */
@Composable
fun LibraryUpdatesSheet(
    entries: List<Entry>,
    updateMode: EntryRuleMode?,
    newChapters: List<EntryNewChapterSharedChoice>,
    downloadSetNote: StringResource?,
    workTitle: (EntryChapterWorkKind) -> StringResource?,
    onUpdateModeSelected: (EntryRuleMode) -> Unit,
    onNewChapterModeSelected: (EntryNewChapterAction, EntryRuleMode) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val presentation = entries.map(Entry::type).selectionEntryTypePresentation()
    Popover(anchor = null, onDismissRequest = onDismissRequest) {
        Column {
            SheetHeader(title = pluralStringResource(MR.plurals.library_updates_title, entries.size, entries.size))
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
                        val title = when (val action = choice.action) {
                            EntryNewChapterAction.Download -> presentation.downloadNewChildrenLabel
                            is EntryNewChapterAction.Work -> workTitle(action.kind) ?: return@forEach
                        }
                        row(key = choice.action.id) {
                            EntryRuleModeRow(
                                title = stringResource(title),
                                mode = choice.mode,
                                onSelect = { onNewChapterModeSelected(choice.action, it) },
                                supportingText = downloadSetNote
                                    ?.takeIf { choice.action == EntryNewChapterAction.Download }
                                    ?.let { stringResource(it) },
                            )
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
    }
}
