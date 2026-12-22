package app.katari.entry.interactions.manga.download

import app.katari.entry.interactions.download.EntryDownloadIdentity
import app.katari.entry.interactions.download.EntryDownloadPhase
import app.katari.entry.interactions.download.EntryDownloadPresentation
import app.katari.entry.interactions.download.EntryDownloadProgress
import app.katari.entry.interactions.download.EntryDownloadQueueGroup
import app.katari.entry.interactions.download.EntryDownloadQueueItem
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import app.katari.entry.interactions.manga.download.model.DownloadState
import app.katari.entry.interactions.manga.download.model.MangaDownload
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.nameOf

internal fun List<MangaDownload>.toMangaEntryDownloadQueueGroups(): List<EntryDownloadQueueGroup> {
    return groupBy { it.source.id }
        .map { (sourceId, downloads) ->
            EntryDownloadQueueGroup(
                sourceId = sourceId,
                sourceName = downloads.firstOrNull()?.source?.name ?: sourceId.toString(),
                entryType = EntryType.MANGA,
                items = downloads.map { it.toEntryDownloadQueueItem() },
            )
        }
}

internal fun MangaDownload.toEntryDownloadStatus(): EntryDownloadStatus {
    return EntryDownloadStatus(
        entryType = EntryType.MANGA,
        chapterId = chapter.id,
        state = status.toEntryDownloadState(),
        progress = progress,
        entryId = entry.id,
        sourceId = entry.source,
    )
}

internal fun MangaDownload.toEntryDownloadQueueItem(): EntryDownloadQueueItem {
    val statusSnapshot = status
    val pagesSnapshot = pages
    val progressSnapshot = totalProgress
    val downloadedImagesSnapshot = downloadedImages
    val failureSnapshot = failure
    return EntryDownloadQueueItem(
        identity = EntryDownloadIdentity.from(entry, chapter),
        state = statusSnapshot.toEntryDownloadState(),
        title = entry.title,
        subtitle = entry.nameOf(chapter),
        dateUpload = chapter.dateUpload,
        chapterNumber = chapter.chapterNumber,
        progress = progressSnapshot,
        progressMax = pagesSnapshot?.size?.times(100) ?: 100,
        presentation = EntryDownloadPresentation(
            phase = statusSnapshot.toEntryDownloadPhase(),
            progress = if (statusSnapshot == DownloadState.DOWNLOADING) {
                pagesSnapshot?.let { EntryDownloadProgress.Units(downloadedImagesSnapshot, it.size) }
                    ?: EntryDownloadProgress.None
            } else {
                EntryDownloadProgress.None
            },
            failure = failureSnapshot.takeIf { statusSnapshot == DownloadState.ERROR },
        ),
    )
}

private fun DownloadState.toEntryDownloadPhase(): EntryDownloadPhase = when (this) {
    DownloadState.NOT_DOWNLOADED -> EntryDownloadPhase.IDLE
    DownloadState.QUEUE -> EntryDownloadPhase.QUEUED
    DownloadState.DOWNLOADING -> EntryDownloadPhase.TRANSFERRING
    DownloadState.DOWNLOADED -> EntryDownloadPhase.COMPLETED
    DownloadState.ERROR -> EntryDownloadPhase.FAILED
}

internal fun DownloadState.toEntryDownloadState(): EntryDownloadState {
    return when (this) {
        DownloadState.NOT_DOWNLOADED -> EntryDownloadState.NOT_DOWNLOADED
        DownloadState.QUEUE -> EntryDownloadState.QUEUE
        DownloadState.DOWNLOADING -> EntryDownloadState.DOWNLOADING
        DownloadState.DOWNLOADED -> EntryDownloadState.DOWNLOADED
        DownloadState.ERROR -> EntryDownloadState.ERROR
    }
}
