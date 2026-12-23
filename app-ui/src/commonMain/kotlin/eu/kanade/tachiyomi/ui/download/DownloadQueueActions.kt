package eu.kanade.tachiyomi.ui.download

import app.katari.entry.interactions.download.EntryDownloadQueueGroup
import app.katari.entry.interactions.download.EntryDownloadQueueItem
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.profiles.core.ProfileManager
import kotlinx.coroutines.flow.first

/** Cancels every queued download but those of other profiles that are locked, which the open one may not cancel. */
suspend fun EntryDownloadRuntimeFeature.cancelAllFor(profiles: ProfileManager) {
    val (kept, cancelled) = queued().partition { profiles.isLockedAway(it.profileId) }
    if (kept.isEmpty()) clearQueue() else cancelQueued(cancelled)
}

/** Tries every failed download again, whichever profile it belongs to. */
suspend fun EntryDownloadRuntimeFeature.retryFailed() {
    retry(queued().filter { it.isFailed })
}

internal val EntryDownloadQueueItem.isFailed: Boolean
    get() = state == EntryDownloadState.ERROR

private suspend fun EntryDownloadRuntimeFeature.queued(): List<EntryDownloadQueueItem> =
    state.first().queue.flatMap(EntryDownloadQueueGroup::items)
