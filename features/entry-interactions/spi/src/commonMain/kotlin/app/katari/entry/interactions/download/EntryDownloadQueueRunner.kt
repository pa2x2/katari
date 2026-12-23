package app.katari.entry.interactions.download

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps idle media downloaders available for new work until the whole queue has drained, or what [only] names of it
 * where that is set.
 */
internal suspend fun runEntryDownloadQueuesUntilIdle(
    processors: Collection<EntryDownloadProcessor>,
    only: Set<EntryDownloadIdentity>? = null,
) = coroutineScope {
    val onlyChapters = only?.mapTo(HashSet()) { it.childId }
    val changed = Channel<Unit>(Channel.CONFLATED)
    fun run(processor: EntryDownloadProcessor): Job = launch {
        processor.runDownloadsUntilIdle(onlyChapters)
    }.also { job -> job.invokeOnCompletion { changed.trySend(Unit) } }

    // Keeps a processor's hasPendingDownloads from starting it again for work it may not do
    suspend fun EntryDownloadProcessor.hasWork(): Boolean =
        if (only == null) hasPendingDownloads() else queueState.first().hasPendingDownloads(only)

    // Every provider must get its initial run, which also awaits its persisted queue restoration.
    val running = processors.associateWith(::run).toMutableMap()
    val observers = processors.map { processor ->
        launch {
            processor.queueState
                .map { queue -> queue.hasPendingDownloads(only) }
                .distinctUntilChanged()
                .collect { changed.trySend(Unit) }
        }
    }
    try {
        while (running.isNotEmpty()) {
            changed.receive()
            running.entries.removeAll { it.value.isCompleted }
            processors.forEach { processor ->
                if (processor !in running && processor.hasWork()) {
                    running[processor] = run(processor)
                }
            }
        }
    } finally {
        observers.forEach { it.cancel() }
        changed.close()
    }
}

private fun List<EntryDownloadQueueGroup>.hasPendingDownloads(only: Set<EntryDownloadIdentity>?): Boolean =
    any { group ->
        group.items.any { it.state == EntryDownloadState.QUEUE && (only == null || it.identity in only) }
    }
