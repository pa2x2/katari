package app.katari.entry.interactions.chapterwork.download

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.queue.EntryChapterWorkFailureCodec
import app.katari.entry.interactions.chapterwork.queue.fail
import app.katari.entry.interactions.chapterwork.queue.workKind
import app.katari.entry.interactions.download.EntryDownloadInteraction
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import kotlinx.coroutines.flow.first
import tachiyomi.domain.entry.model.QueuedChapterWork
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository
import tachiyomi.domain.entry.repository.EntryRepository

/**
 * Moves chapters that wait for their download on, for every kind: they are queued once downloaded, and fail when
 * their download fails or disappears. Chapters that failed that way wait again when their download is retried.
 * [onReady] is called when chapters became ready to work on.
 */
internal class EntryChapterWorkDownloadChaining(
    private val repository: EntryChapterWorkQueueRepository,
    private val download: EntryDownloadInteraction,
    private val entries: EntryRepository,
    private val chapters: EntryChapterRepository,
    private val onReady: () -> Unit,
) {
    /** Reconciles waiting chapters with the restored download queue, then follows download status changes. */
    suspend fun run() {
        // Before the download queue is restored every waiting chapter would look abandoned.
        download.isInitializing.first { !it }
        reconcile()
        download.updates().collect(::onDownloadStatus)
    }

    private suspend fun reconcile() {
        reconcileWaiting()
        // Queued work outlives the process; start the worker in case the system dropped it.
        if (repository.getAll().any { it.state == QueuedChapterWork.State.Queued }) onReady()
    }

    private suspend fun reconcileWaiting() {
        val waiting = repository.getAll().filter { it.state == QueuedChapterWork.State.WaitingForDownload }
        if (waiting.isEmpty()) return
        val queuedForDownload = download.queueState.first()
            .flatMap { it.items }
            .filter { it.state != EntryDownloadState.ERROR }
            .mapTo(HashSet()) { it.childId }
        waiting.forEach { item ->
            val entry = entries.getEntryById(item.entryId)
            val chapter = chapters.getChapterById(item.chapterId)
            when {
                entry != null && chapter != null && download.isDownloaded(entry, chapter, skipCache = true) ->
                    repository.setState(item.kind, item.chapterId, QueuedChapterWork.State.Queued)
                item.chapterId in queuedForDownload -> Unit
                else -> repository.fail(item.workKind, item.chapterId, EntryChapterWorkFailure.DownloadMissing)
            }
        }
    }

    private suspend fun onDownloadStatus(status: EntryDownloadStatus) {
        var ready = false
        repository.getAll().filter { it.chapterId == status.chapterId }.forEach { item ->
            val waiting = item.state == QueuedChapterWork.State.WaitingForDownload
            when (status.state) {
                // A chapter that failed for want of its download is worked on once the user gets it downloaded.
                EntryDownloadState.DOWNLOADED -> if (waiting || item.failedForDownload()) {
                    repository.setState(item.kind, item.chapterId, QueuedChapterWork.State.Queued)
                    ready = true
                }
                EntryDownloadState.ERROR -> if (waiting) {
                    repository.fail(item.workKind, item.chapterId, EntryChapterWorkFailure.DownloadFailed)
                }
                EntryDownloadState.NOT_DOWNLOADED -> if (waiting) {
                    repository.fail(item.workKind, item.chapterId, EntryChapterWorkFailure.DownloadMissing)
                }
                EntryDownloadState.QUEUE, EntryDownloadState.DOWNLOADING -> if (item.failedForDownload()) {
                    repository.setState(item.kind, item.chapterId, QueuedChapterWork.State.WaitingForDownload)
                }
            }
        }
        if (ready) onReady()
    }

    private fun QueuedChapterWork.failedForDownload(): Boolean =
        state == QueuedChapterWork.State.Failed &&
            EntryChapterWorkFailureCodec.decode(failure).let {
                it == EntryChapterWorkFailure.DownloadFailed || it == EntryChapterWorkFailure.DownloadMissing
            }
}
