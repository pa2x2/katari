package eu.kanade.tachiyomi.ui.entry.deletion

import androidx.compose.runtime.Composable
import app.katari.entry.ui.downloads.DownloadResultWording
import app.katari.entry.ui.downloads.SharedLossWording
import app.katari.entry.ui.downloads.sharedLossText
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.presentation.kit.dialog.ConfirmDialog
import eu.kanade.presentation.entry.selectionEntryTypePresentation
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks before the downloads of [chapters] are deleted. [results] says of how many of them each kind of result goes
 * with its download.
 */
@Composable
internal fun DeleteChapterDownloadsDialog(
    chapters: ChaptersToDelete,
    results: List<Pair<DownloadResultWording, Int>>,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    val name = chapters.name()
    val count = chapters.items.size
    ConfirmDialog(
        title = name?.let { stringResource(MR.strings.delete_download_of, it) }
            ?: pluralStringResource(MR.plurals.delete_downloads_question, count, count),
        text = listOfNotNull(
            (listOfNotNull(chapters.whatStays()) + results.map { (wording, of) -> wording.goesToo(count, of) })
                .joinToString(" ")
                .ifEmpty { null },
            sharedLossText(chapters.sharing, SharedLossWording.Downloads, count, chapters.titles),
        ).joinToString("\n\n").ifEmpty { null },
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

/** Says that what the downloads are of stays where it is; null for a single title outside the library. */
@Composable
private fun ChaptersToDelete.whatStays(): String? = when (val title = singleTitle) {
    null -> pluralStringResource(
        items.map { it.entry.type }.selectionEntryTypePresentation().childrenStayInListPlural,
        items.size,
    )
    else -> pluralStringResource(MR.plurals.titles_stay_in_library, 1).takeIf { title.favorite }
}

@Composable
private fun DownloadResultWording.goesToo(chapters: Int, withResult: Int): String =
    if (chapters == 1) stringResource(ofOneDeletedToo) else pluralStringResource(deletedToo, withResult, withResult)
