package app.katari.entry.interactions.download

import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Emits a download when it joins [queue] and whenever its status changes, including the status it had when it left the
 * queue. A download leaves the queue right after it finishes or is cancelled, which can stop its status from being
 * watched before that last change was seen, so the change is emitted on leaving instead.
 */
fun <T : Any, S> observeEntryDownloadStatuses(
    queue: Flow<List<T>>,
    keyOf: (T) -> Long,
    statusOf: (T) -> StateFlow<S>,
): Flow<T> = channelFlow {
    val watches = HashMap<Long, StatusWatch<T, S>>()
    queue.collect { downloads ->
        val queued = downloads.associateBy(keyOf)
        // Compared by reference: a chapter queued again has a new download, which the old one may equal
        watches.filter { (key, watch) -> queued[key] !== watch.download }.forEach { (key, watch) ->
            watches.remove(key)
            watch.job.cancelAndJoin()
            if (key !in queued && watch.lastSent != statusOf(watch.download).value) send(watch.download)
        }
        queued.filterKeys { it !in watches }.forEach { (key, download) ->
            val status = statusOf(download)
            val watch = StatusWatch(download, status.value)
            send(download)
            watch.job = launch {
                status.drop(1).collect {
                    watch.lastSent = it
                    send(download)
                }
            }
            watches[key] = watch
        }
    }
}

private class StatusWatch<T, S>(val download: T, var lastSent: S) {
    lateinit var job: Job
}
