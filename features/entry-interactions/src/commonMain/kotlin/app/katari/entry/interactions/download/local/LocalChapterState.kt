package app.katari.entry.interactions.download.local

import app.katari.entry.interactions.download.EntryDownloadState
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.source.local.server.FilePlace
import tachiyomi.source.local.server.LocalTitlePlaces

/**
 * Of a chapter of a title of [type] that isn't in the queue. What the person put here themselves is kept, and so is a
 * download of a title that keeps all its files here, as neither is deleted by itself.
 */
internal fun LocalTitlePlaces.downloadState(type: EntryType, chapterUrl: String): EntryDownloadState =
    when (chapter(type, chapterUrl)) {
        is FilePlace.OnServer -> EntryDownloadState.NOT_DOWNLOADED
        is FilePlace.Downloaded ->
            if (titleOf(type, chapterUrl)?.keptBy == null) EntryDownloadState.DOWNLOADED else EntryDownloadState.KEPT
        is FilePlace.Own, null -> EntryDownloadState.KEPT
    }
