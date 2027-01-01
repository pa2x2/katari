package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.download.EntryDownloadState
import eu.kanade.tachiyomi.ui.entry.chapters.EntryChapterList
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.shortFileSize
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.server.FilePlace

/**
 * Where the file of a local title's chapter is, such as "On the server · 121 MB"; null where that needs no saying.
 * [downloadProgress], 0–100, is only read while it is being downloaded.
 */
@Composable
fun entryChapterPlace(item: EntryChapterList.Item, downloadProgress: () -> Int): String? =
    when (val place = item.place) {
        null -> null
        is FilePlace.Downloaded -> stringResource(MR.strings.place_on_this_device)
        is FilePlace.Own -> place.sizeOfOther?.let { size ->
            stringResource(MR.strings.local_file_server_has_other) + SEPARATOR + fileSize(size)
        } ?: stringResource(MR.strings.place_on_this_device)
        is FilePlace.OnServer -> {
            val size = fileSize(place.size)
            val sender = place.sender
            when {
                item.downloadState == EntryDownloadState.DOWNLOADING -> stringResource(
                    MR.strings.downloading_amount_of_total,
                    shortFileSize(place.size * downloadProgress() / 100),
                    shortFileSize(place.size),
                )
                sender != null -> {
                    val device = sender.ifEmpty { stringResource(MR.strings.another_device) }
                    stringResource(MR.strings.local_file_being_sent, device) + SEPARATOR + size
                }
                else -> stringResource(MR.strings.place_on_server) + SEPARATOR + size
            }
        }
    }

private const val SEPARATOR = " · "
