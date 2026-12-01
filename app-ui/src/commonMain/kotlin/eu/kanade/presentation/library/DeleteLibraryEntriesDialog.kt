package eu.kanade.presentation.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.DialogScrollEdges
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.components.EntryCover
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Whether removing [entries] may also delete their downloaded items: none of them is local, whose files are the entry
 * itself, and some of them is of a type that downloads.
 */
fun offersDownloadedItemsRemoval(entries: List<Entry>, downloads: EntryDownloadRuntimeFeature): Boolean =
    entries.none { it.source == LOCAL_SOURCE_ID } && entries.any { downloads.isApplicable(it.type) }

/** A merged entry being removed, named by [name], and the [titles] that leave the library with it. */
data class RemovedMergedEntry(val name: String, val titles: List<RemovedTitle>)

data class RemovedTitle(val entry: Entry, val sourceName: String)

/**
 * Asks how to remove [entryCount] library entries. When [mergedEntries] has the only one, the dialog lists the titles
 * that leave with it; when there are several entries, it names each merged entry and how many titles it takes along.
 */
@Composable
fun DeleteLibraryEntriesDialog(
    entryCount: Int,
    mergedEntries: List<RemovedMergedEntry>,
    offersDownloadedItems: Boolean,
    onDismissRequest: () -> Unit,
    onConfirm: (Boolean, Boolean) -> Unit,
) {
    var list by remember {
        mutableStateOf(
            buildList<CheckboxState.State<StringResource>> {
                add(CheckboxState.State.None(MR.strings.manga_from_library))
                if (offersDownloadedItems) {
                    add(CheckboxState.State.None(MR.strings.downloaded_chapters))
                }
            },
        )
    }
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.action_remove),
        icon = MaterialSymbols.Rounded.Delete,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_remove),
            onClick = {
                onDismissRequest()
                onConfirm(
                    list[0].isChecked,
                    list.getOrElse(1) { CheckboxState.State.None(0) }.isChecked,
                )
            },
            enabled = list.any { it.isChecked },
            destructive = true,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        val scrollState = rememberLazyListState()
        // Everything above the buttons scrolls as one, so a merged entry with many titles still leaves the checkboxes
        // room in a short window.
        DialogScrollEdges(scrollState) {
            RowList(state = scrollState) {
                val single = mergedEntries.singleOrNull()?.takeIf { entryCount == 1 }
                when {
                    single != null -> {
                        item {
                            LeavingSentence(
                                pluralStringResource(
                                    MR.plurals.remove_merged_entry_titles,
                                    single.titles.size,
                                    single.titles.size,
                                    single.name,
                                ),
                            )
                        }
                        rowGroupItems(single.titles, key = { it.entry.id }) { LeavingTitleRow(it) }
                    }
                    mergedEntries.isNotEmpty() -> item {
                        LeavingSentence(leavingEntriesSentence(entryCount, mergedEntries))
                    }
                }
                items(list) { state ->
                    CheckRow(
                        title = stringResource(state.value),
                        subtitle = stringResource(MR.strings.remove_downloads_of_every_title).takeIf {
                            state.value == MR.strings.downloaded_chapters && mergedEntries.isNotEmpty()
                        },
                        checked = state.isChecked,
                        onCheckedChange = {
                            val index = list.indexOf(state)
                            if (index != -1) {
                                val mutableList = list.toMutableList()
                                mutableList[index] = state.next() as CheckboxState.State<StringResource>
                                list = mutableList.toList()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LeavingSentence(text: String) {
    Text(text = text, modifier = Modifier.padding(bottom = KatariTheme.spacing.s))
}

@Composable
private fun LeavingTitleRow(title: RemovedTitle) {
    CoverRow(
        cover = {
            EntryCover.Book(modifier = Modifier.fillMaxSize(), data = title.entry, frame = CoverFrame.Thumbnail)
        },
    ) {
        Text(
            text = title.entry.displayTitle,
            role = TextRole.ItemTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = title.sourceName, role = TextRole.Supporting, maxLines = 1)
    }
}

@Composable
private fun leavingEntriesSentence(entryCount: Int, mergedEntries: List<RemovedMergedEntry>): String {
    val leaving = pluralStringResource(MR.plurals.remove_entries_leave_library, entryCount, entryCount)
    val takenAlong = mergedEntries.map { merged ->
        pluralStringResource(
            MR.plurals.remove_merged_entry_takes_titles,
            merged.titles.size,
            merged.titles.size,
            merged.name,
        )
    }
    return (listOf(leaving) + takenAlong).joinToString(" ")
}
