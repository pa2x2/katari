package app.katari.entry.interactions.download

import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Feature-owned access to the shared download queue and its persisted runtime state. */
interface EntryDownloadRuntimeFeature {
    /**
     * Emits once persisted downloaded content can be read, then whenever it changes. Collectors rely on the first
     * emission to show download state. Queue changes are exposed by [state] and [statusUpdates].
     */
    val changes: Flow<Unit>

    /**
     * Current queue membership, ordering, phase and progress, together with runtime flags.
     * A collector needs only this stream to render the queue, including when it subscribes mid-transfer.
     */
    val state: Flow<EntryDownloadRuntimeState>

    fun isApplicable(type: EntryType): Boolean

    fun statusUpdates(): Flow<EntryDownloadStatus>

    fun start()
    fun pause()

    /**
     * Lets the downloads in the queue now go over any network, also while downloads are limited to Wi-Fi. Ones queued
     * later wait as before.
     */
    fun allowAnyNetworkForQueue()
    fun clearQueue()
    fun reorderQueue(items: List<EntryDownloadQueueItem>)
    fun reorderEntry(type: EntryType, sourceId: Long, entryId: Long, moveToTop: Boolean)

    /** Tries the failed downloads among [items] again; other failed downloads stay failed. */
    fun retry(items: List<EntryDownloadQueueItem>)
    fun cancelQueued(items: List<EntryDownloadQueueItem>)
    fun cancelQueued(type: EntryType, childId: Long): EntryDownloadStatus?

    /**
     * Returns how many of each of [entries]' stored chapters are downloaded, by entry id, as the entry's chapter list
     * marks them. A download left of a chapter the source no longer lists isn't counted. An entry missing from the
     * result has none.
     */
    suspend fun downloadCounts(entries: List<Entry>): Map<Long, Int>
    fun totalDownloadCount(): Int
    fun isDownloaded(entry: Entry, chapter: EntryChapter, skipCache: Boolean = false): Boolean

    /** Returns how many bytes the download of [chapter] of [entry] takes; null when it isn't downloaded. */
    suspend fun downloadSize(entry: Entry, chapter: EntryChapter): Long?

    /** Returns null when the Entry type does not contribute the download runtime. */
    fun status(
        type: EntryType,
        childId: Long,
        childName: String,
        childScanlator: String?,
        childUrl: String,
        entryTitle: String,
        sourceId: Long,
    ): EntryDownloadStatus?

    /**
     * Returns the status of each of [chapters] of [entry] by chapter id, looking up the queue and downloads once.
     * Returns null when the Entry type does not contribute the download runtime.
     */
    fun statuses(entry: Entry, chapters: List<EntryChapter>): Map<Long, EntryDownloadStatus>?
}

data class EntryDownloadRuntimeState(
    val queue: List<EntryDownloadQueueGroup> = emptyList(),
    val isInitializing: Boolean = false,
    val isRunning: Boolean = false,
    /** Whether the user paused the queue since the app started. */
    val isPaused: Boolean = false,
    /** Whether the queue goes as soon as it can, also while it waits; false while the user has it stopped. */
    val isRequested: Boolean = true,
    /** What keeps queued downloads waiting; null while all of them may go, and while the user has them stopped. */
    val hold: EntryDownloadHold? = null,
) {
    /** What the whole queue waits for; null while any of it may go, and while the user has it stopped. */
    val waitingFor: EntryDownloadWait?
        get() = hold?.takeIf { it.holdsAll }?.waitingFor
}

/** Keeps every queued download waiting for [waitingFor] but the [exempt] ones, such as those let over any network. */
data class EntryDownloadHold(
    val waitingFor: EntryDownloadWait,
    val exempt: Set<EntryDownloadIdentity> = emptySet(),
) {
    val holdsAll: Boolean
        get() = exempt.isEmpty()
}
