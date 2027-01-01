package app.katari.entry.interactions.chapterwork.download

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.queue.EntryChapterWorkFailureCodec
import app.katari.entry.interactions.chapterwork.queue.fail
import app.katari.entry.interactions.chapterwork.queue.isLackOfDownload
import app.katari.entry.interactions.chapterwork.queue.workKind
import app.katari.entry.interactions.download.EntryDownloadInteraction
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.download.EntryDownloadStatus
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.QueuedChapterWork
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository
import tachiyomi.domain.entry.repository.EntryRepository

/**
 * Moves chapters that wait for their download on, for every kind and whichever profile is open: they are queued once
 * downloaded, and fail when their download fails or disappears. Chapters that failed that way wait again when their
 * download is retried. [startWork] is called when chapters of the open profile became ready to work on.
 */
internal class EntryChapterWorkDownloadChaining(
    private val repository: EntryChapterWorkQueueRepository,
    private val download: EntryDownloadInteraction,
    private val entries: EntryRepository,
    private val chapters: EntryChapterRepository,
    private val startWork: () -> Unit,
) {
    suspend fun run(): Unit = coroutineScope {
        // Before the download queue is restored every waiting chapter would look abandoned.
        download.isInitializing.first { !it }
        settleRestored()
        launch { download.updates().collect(::onDownloadStatus) }
        launch { queueDownloaded() }
        launch { startQueued() }
    }

    /** Settles chapters whose download finished or went away without this process seeing it. */
    private suspend fun settleRestored() {
        val waiting = repository.subscribeWaitingForDownload().first()
        if (waiting.isEmpty()) return
        val queuedForDownload = download.queueState.first()
            .flatMap { it.items }
            .filter { it.state != EntryDownloadState.ERROR }
            .mapTo(HashSet()) { it.childId }
        waiting.filter { it.chapterId !in queuedForDownload }.forEach { item ->
            val entry = entries.getEntryById(item.entryId, item.profileId)
            val chapter = chapters.getChapterById(item.chapterId)
            if (entry != null && chapter != null && download.isDownloaded(entry, chapter, skipCache = true)) {
                repository.setState(item.kind, item.chapterId, QueuedChapterWork.State.Queued)
            } else {
                repository.fail(item.workKind, item.chapterId, EntryChapterWorkFailure.DownloadMissing)
            }
        }
    }

    /**
     * Queues waiting chapters by what is downloaded rather than by a download finishing, which may not be told: files
     * the downloads didn't know of are found without one, and a download may finish before its chapter waits here.
     */
    private suspend fun queueDownloaded() {
        combine(
            repository.subscribeWaitingForDownload(),
            download.changes.onStart { emit(Unit) },
        ) { waiting, _ -> waiting }
            .collect { waiting ->
                waiting.groupBy { it.entryId to it.profileId }.forEach { (key, items) ->
                    val (entryId, profileId) = key
                    val entry = entries.getEntryById(entryId, profileId) ?: return@forEach
                    val ids = items.mapTo(HashSet()) { it.chapterId }
                    val waitedFor = chapters.getChaptersByEntryIdAwait(entryId).filter { it.id in ids }
                    val downloaded = download.getDownloadedChapterIds(entry, waitedFor)
                    items.filter { it.chapterId in downloaded }.forEach { item ->
                        repository.setState(item.kind, item.chapterId, QueuedChapterWork.State.Queued)
                    }
                }
            }
    }

    /**
     * Starts the work whenever the open profile's queue has chapters it didn't have before, as when they were just
     * downloaded or that profile was just opened: the work ends with the queue of the profile that was open.
     */
    private suspend fun startQueued() {
        var known = emptySet<Pair<String, Long>>()
        repository.subscribeAll().collect { items ->
            val queued = items.filter { it.state == QueuedChapterWork.State.Queued }
                .mapTo(HashSet()) { it.kind to it.chapterId }
            if (!known.containsAll(queued)) startWork()
            known = queued
        }
    }

    private suspend fun onDownloadStatus(status: EntryDownloadStatus) {
        repository.getByChapters(listOf(status.chapterId)).forEach { item ->
            val waiting = item.state == QueuedChapterWork.State.WaitingForDownload
            when (status.state) {
                EntryDownloadState.ERROR -> if (waiting) {
                    repository.fail(item.workKind, item.chapterId, EntryChapterWorkFailure.DownloadFailed)
                }
                EntryDownloadState.NOT_DOWNLOADED, EntryDownloadState.DAMAGED -> if (waiting) {
                    repository.fail(item.workKind, item.chapterId, EntryChapterWorkFailure.DownloadMissing)
                }
                // A chapter that failed for want of its download is worked on once the user gets it downloaded.
                EntryDownloadState.QUEUE,
                EntryDownloadState.DOWNLOADING,
                EntryDownloadState.DOWNLOADED,
                EntryDownloadState.KEPT,
                ->
                    if (item.failedForDownload()) {
                        repository.setState(item.kind, item.chapterId, QueuedChapterWork.State.WaitingForDownload)
                    }
            }
        }
    }

    private fun QueuedChapterWork.failedForDownload(): Boolean =
        state == QueuedChapterWork.State.Failed && EntryChapterWorkFailureCodec.decode(failure).isLackOfDownload
}
