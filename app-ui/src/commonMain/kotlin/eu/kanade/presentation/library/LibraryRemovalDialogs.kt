package eu.kanade.presentation.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.library.membership.EntryLibraryRemovalQuestion
import app.katari.entry.ui.library.RemoveFromLibraryDialog
import app.katari.entry.ui.library.RemovedMergedEntry
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.dialog.ConfirmDialog
import eu.kanade.presentation.entry.selectionEntryTypePresentation
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The library entries named [names] about to leave the library, as [question] asks about them: one for each merged
 * entry, whose titles are in [mergedEntries], and for each other title.
 */
@Immutable
data class LibraryRemoval(
    val question: EntryLibraryRemovalQuestion,
    val names: List<String>,
    val mergedEntries: List<RemovedMergedEntry> = emptyList(),
)

/** [RemoveFromLibraryDialog] for [removal]. */
@Composable
fun LibraryRemovalDialog(
    removal: LibraryRemoval,
    onDismissRequest: () -> Unit,
    onConfirm: (removeDownloads: Boolean) -> Unit,
) {
    val question = removal.question
    val count = question.downloadedChapters
    val presentation = question.entries.map(Entry::type).selectionEntryTypePresentation()
    RemoveFromLibraryDialog(
        names = removal.names,
        mergedEntries = removal.mergedEntries,
        alsoDeleteLabel = if (count > 0) {
            pluralStringResource(presentation.alsoDeleteDownloadsPlural, count, count)
        } else {
            null
        },
        removeDownloads = question.removeDownloads,
        onDismissRequest = onDismissRequest,
        onConfirm = onConfirm,
    )
}

/** The [count] downloaded chapters of [entries], shown in the library as [names], that are about to be deleted. */
@Immutable
data class LibraryDownloadsDeletion(val entries: List<Entry>, val names: List<String>, val count: Int)

/** Asks before the downloads of titles are deleted while the titles stay in the library. */
@Composable
fun DeleteLibraryDownloadsDialog(
    deletion: LibraryDownloadsDeletion,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    val presentation = deletion.entries.map(Entry::type).selectionEntryTypePresentation()
    val names = deletion.names
    ConfirmDialog(
        title = names.singleOrNull()?.let { stringResource(MR.strings.delete_downloads_of_title, it) }
            ?: pluralStringResource(MR.plurals.delete_downloads_of_titles, names.size, names.size),
        text = listOf(
            pluralStringResource(presentation.deletedDownloadsPlural, deletion.count, deletion.count),
            pluralStringResource(MR.plurals.titles_stay_in_library, names.size),
        ).joinToString(" "),
        confirmLabel = stringResource(MR.strings.action_delete),
        onConfirm = {
            onDismissRequest()
            onConfirm()
        },
        onDismissRequest = onDismissRequest,
        destructive = true,
        icon = MaterialSymbols.Rounded.Delete,
    )
}
