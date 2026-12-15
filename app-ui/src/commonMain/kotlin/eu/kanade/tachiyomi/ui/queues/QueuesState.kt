package eu.kanade.tachiyomi.ui.queues

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFeature
import app.katari.entry.interactions.chapterwork.EntryChapterWorkStatus
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Where the queues stand together, as the rows that open them tell: More's Queues row and the sidebar's. */
sealed interface QueuesState {
    data object Empty : QueuesState

    /** Nothing in the queues can run until the user resumes them. */
    data class Paused(val pending: Int) : QueuesState

    data class Running(val pending: Int) : QueuesState
}

/**
 * The download queue and each kind of chapter work together. Failed chapter work is not pending. Chapter work that
 * only waits for its downloads doesn't run by itself, so the download queue decides whether it is paused.
 */
fun queuesState(
    downloads: EntryDownloadRuntimeFeature,
    chapterWork: Set<ChapterWorkPresentation>,
): Flow<QueuesState> {
    val downloadQueue = downloads.state.map { runtime ->
        val pending = runtime.queue.sumOf { it.items.size }
        QueueStand(pending = pending, running = pending > 0 && runtime.isRunning)
    }
    val stands = listOf(downloadQueue) + chapterWork.map { it.feature.stand() }
    return combine(stands) { queues ->
        val pending = queues.sumOf { it.pending }
        when {
            pending == 0 -> QueuesState.Empty
            queues.any { it.running } -> QueuesState.Running(pending)
            else -> QueuesState.Paused(pending)
        }
    }.distinctUntilChanged()
}

private data class QueueStand(val pending: Int, val running: Boolean)

private fun EntryChapterWorkFeature.stand(): Flow<QueueStand> = combine(queue, paused) { items, paused ->
    QueueStand(
        pending = items.count { it.status !is EntryChapterWorkStatus.Failed },
        running = !paused && items.any {
            it.status is EntryChapterWorkStatus.Queued || it.status is EntryChapterWorkStatus.Working
        },
    )
}
