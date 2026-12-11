package eu.kanade.tachiyomi.ui.more

import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Where the download queue stands, as the pages that open it tell: More's Downloads row and the sidebar's. */
sealed interface DownloadQueueState {
    data object Stopped : DownloadQueueState
    data class Paused(val pending: Int) : DownloadQueueState
    data class Downloading(val pending: Int) : DownloadQueueState
}

fun EntryDownloadRuntimeFeature.queueState(): Flow<DownloadQueueState> = state.map { runtime ->
    val queueSize = runtime.queue.sumOf { it.items.size }
    when {
        queueSize == 0 -> DownloadQueueState.Stopped
        !runtime.isRunning -> DownloadQueueState.Paused(queueSize)
        else -> DownloadQueueState.Downloading(queueSize)
    }
}
