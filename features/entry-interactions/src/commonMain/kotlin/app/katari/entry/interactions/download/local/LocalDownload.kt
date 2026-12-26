package app.katari.entry.interactions.download.local

import app.katari.entry.interactions.download.EntryDownloadFailure
import app.katari.entry.interactions.download.EntryDownloadIdentity
import app.katari.entry.interactions.download.EntryDownloadPresentation
import app.katari.entry.interactions.download.EntryDownloadProgress
import app.katari.entry.interactions.download.EntryDownloadQueueItem
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.nameOf

/** A chapter of a local title in the queue of those to come from the server. */
internal data class LocalDownload(
    val entry: Entry,
    val chapter: EntryChapter,
    val state: State = State.Queued,
) {
    val id: Long get() = chapter.id

    sealed interface State {
        data object Queued : State

        data class Downloading(val percent: Int) : State

        /** Where it [wasServerAway], it goes again once the server was reached. */
        data class Failed(val failure: EntryDownloadFailure, val wasServerAway: Boolean = false) : State
    }

    fun toStatus() = EntryDownloadStatus(
        entryType = entry.type,
        chapterId = chapter.id,
        state = downloadState,
        progress = percent,
        entryId = entry.id,
        sourceId = entry.source,
        failure = failure,
    )

    fun toQueueItem() = EntryDownloadQueueItem(
        identity = EntryDownloadIdentity.from(entry, chapter),
        state = downloadState,
        title = entry.title,
        subtitle = entry.nameOf(chapter),
        dateUpload = chapter.dateUpload,
        chapterNumber = chapter.chapterNumber,
        progress = percent,
        progressMax = 100,
        presentation = EntryDownloadPresentation.forState(downloadState).copy(
            progress = if (percent > 0) EntryDownloadProgress.Percent(percent) else EntryDownloadProgress.None,
            failure = failure,
        ),
    )

    private val downloadState: EntryDownloadState
        get() = when (state) {
            State.Queued -> EntryDownloadState.QUEUE
            is State.Downloading -> EntryDownloadState.DOWNLOADING
            is State.Failed -> EntryDownloadState.ERROR
        }

    private val percent: Int get() = (state as? State.Downloading)?.percent ?: 0

    private val failure: EntryDownloadFailure? get() = (state as? State.Failed)?.failure
}
