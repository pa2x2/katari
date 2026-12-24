package app.katari.entry.interactions.download

import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.selects.select

/**
 * One run of the download queue in the background, as each platform's download work starts it: it downloads until the
 * queue is empty. Downloads go only while [conditions] allow them; when they stop allowing them, the transfers stop
 * where they are and go on once they are allowed again.
 */
class EntryDownloadRun internal constructor(
    private val downloads: EntryDownloadRuntimeCoordinator,
    private val conditions: EntryDownloadConditions,
) {
    /**
     * @param onPending called each time downloads are pending, before they wait for their conditions; Android's worker
     * goes to the foreground there.
     */
    suspend fun run(onPending: suspend () -> Unit = {}) {
        while (downloads.hasPendingDownloads()) {
            onPending()
            val go = conditions.awaitGo()
            val failedBefore = failed()
            downloadWhileAllowed(go)
            // They failed because the storage went away while they ran, so they wait for it with the rest
            if (conditions.isStorageUnusable()) downloads.retry(failed() - failedBefore.toSet())
        }
    }

    /** Downloads what [go] lets go until none of it is left, or until that is no longer allowed. */
    private suspend fun downloadWhileAllowed(go: EntryDownloadPermit.Go) = coroutineScope {
        val processing = async { downloads.runDownloadsUntilIdle(go.only) }
        val ended = async { conditions.permits.first { it.ends(go) } }
        select {
            processing.onAwait { ended.cancelAndJoin() }
            ended.onAwait { processing.cancelAndJoin() }
        }
    }

    // A wider permit doesn't end the run, which would restart its transfers; the next one takes the rest
    private fun EntryDownloadPermit.ends(go: EntryDownloadPermit.Go): Boolean = when (this) {
        is EntryDownloadPermit.Held -> true
        is EntryDownloadPermit.Go -> go.only == null && only != null
    }

    private suspend fun failed(): List<EntryDownloadQueueItem> = downloads.queuedNow()
        .filter { it.state == EntryDownloadState.ERROR }
}
