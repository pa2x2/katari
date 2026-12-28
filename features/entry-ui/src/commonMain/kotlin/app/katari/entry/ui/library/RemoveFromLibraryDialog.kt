package app.katari.entry.ui.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.ui.cover.EntryCover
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
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** A merged entry being removed, named by [name], and the [titles] that leave the library with it. */
@Immutable
data class RemovedMergedEntry(val name: String, val titles: List<RemovedTitle>)

@Immutable
data class RemovedTitle(val entry: Entry, val sourceName: String)

/**
 * Asks before the library entries named [names] leave the library, wherever that is asked for, and whether what is
 * downloaded of them goes too. When [mergedEntries] has the only one, the dialog lists the titles that leave with it;
 * when there are several entries, it says how many titles each merged one takes along.
 *
 * @param alsoDeleteLabel offers to delete the downloads and says how many there are; null where there are none.
 * @param removeDownloads whether that is picked to begin with.
 * @param stayingDownloads says which downloads stay in any case; null where none do.
 */
@Composable
fun RemoveFromLibraryDialog(
    names: List<String>,
    mergedEntries: List<RemovedMergedEntry>,
    alsoDeleteLabel: String?,
    removeDownloads: Boolean,
    stayingDownloads: String?,
    onDismissRequest: () -> Unit,
    onConfirm: (removeDownloads: Boolean) -> Unit,
) {
    var deletes by rememberSaveable { mutableStateOf(removeDownloads) }
    val title = names.singleOrNull()?.let { stringResource(MR.strings.remove_title_from_library, it) }
        ?: pluralStringResource(MR.plurals.remove_titles_from_library, names.size, names.size)
    val hasContent = mergedEntries.isNotEmpty() || alsoDeleteLabel != null || stayingDownloads != null
    Dialog(
        onDismissRequest = onDismissRequest,
        title = title,
        icon = MaterialSymbols.Rounded.Delete,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_remove),
            onClick = {
                onDismissRequest()
                onConfirm(alsoDeleteLabel != null && deletes)
            },
            destructive = true,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        content = if (hasContent) {
            {
                val scrollState = rememberLazyListState()
                // Everything above the buttons scrolls as one, so a merged entry with many titles still leaves the
                // checkbox room in a short window.
                DialogScrollEdges(scrollState) {
                    RowList(state = scrollState) {
                        val single = mergedEntries.singleOrNull()?.takeIf { names.size == 1 }
                        if (single != null) {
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
                            item { RowGroupGap() }
                        } else if (mergedEntries.isNotEmpty()) {
                            item { LeavingSentence(takenAlongSentences(mergedEntries)) }
                        }
                        if (stayingDownloads != null) {
                            item { LeavingSentence(stayingDownloads) }
                        }
                        if (alsoDeleteLabel != null) {
                            item {
                                CheckRow(
                                    title = alsoDeleteLabel,
                                    checked = deletes,
                                    onCheckedChange = { deletes = it },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun LeavingSentence(text: String) {
    Text(text = text, modifier = Modifier.padding(bottom = KatariTheme.spacing.s))
}

@Composable
private fun LeavingTitleRow(title: RemovedTitle) {
    CoverRow(
        cover = {
            EntryCover.Book(
                modifier = Modifier.fillMaxSize(),
                data = title.entry,
                title = title.entry.displayTitle,
                frame = CoverFrame.Thumbnail,
            )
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
private fun takenAlongSentences(mergedEntries: List<RemovedMergedEntry>): String = mergedEntries
    .map { merged ->
        pluralStringResource(
            MR.plurals.remove_merged_entry_takes_titles,
            merged.titles.size,
            merged.titles.size,
            merged.name,
        )
    }
    .joinToString(" ")
