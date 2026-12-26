package app.katari.entry.interactions.chapterwork

import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/**
 * One kind of background work on downloaded chapters, whose results are kept with the downloads so a chapter opened
 * later shows them straight away. Every kind shares one queue order and one worker, so two kinds never run at once;
 * each kind keeps its own pause and its own conditions.
 */
interface EntryChapterWorkFeature {
    val kind: EntryChapterWorkKind

    /** Whether chapters of any Entry type can be worked on, so its settings have a use. */
    val isOffered: Boolean

    /** Whether chapters of an entry of [type] from the source [sourceId] can be worked on. */
    fun isApplicable(type: EntryType, sourceId: Long): Boolean

    /** The active profile's chapters queued for this kind, in processing order. */
    val queue: Flow<List<EntryChapterWorkQueueItem>>

    /** What this kind's queued chapters wait for before they are worked on; null when they may be worked on now. */
    val waiting: Flow<EntryChapterWorkWaiting?>

    /** Whether the user paused this kind; its queued chapters stay queued until it is resumed. */
    val paused: Flow<Boolean>

    /** Pauses this kind; its chapter being worked on stops, and goes on from there once resumed where it can. */
    fun pause()

    fun resume()

    /** Statuses of [entry]'s chapters that are done, queued or failed. */
    fun observeStatuses(entry: Entry): Flow<Map<Long, EntryChapterWorkStatus>>

    /**
     * Queues [chapters] with what [entry]'s and the profile's settings resolve to, for callers that cannot resolve
     * requirements with the user first. When the work still needs setting up, the chapters are recorded as failed for
     * that, so the user finds them in the queue with a way to fix it; a series the work is turned off for is skipped.
     */
    suspend fun enqueueWithCurrentSettings(entry: Entry, chapters: List<EntryChapter>)

    /** [entry]'s downloaded chapters that have no result and are not queued. */
    suspend fun undoneDownloads(entry: Entry): List<EntryChapter>

    /** Moves queued chapters ahead of the rest of the queue. */
    suspend fun startNow(chapterIds: List<Long>)

    /** Queues failed chapters again, with what the settings resolve to now where their setup stopped working. */
    suspend fun retry(chapterIds: List<Long>)

    /** Retries, as [retry], every chapter of every profile whose own work failed rather than its download. */
    suspend fun retryFailed()

    /** Removes chapters from the queue; a chapter being worked on stops, and no partial result shows anywhere. */
    suspend fun cancel(chapterIds: List<Long>)

    /** Removes every chapter of the active profile queued for this kind. */
    suspend fun cancelAll()

    /** Deletes the results of [chapters] and keeps their downloads. */
    suspend fun deleteResults(entry: Entry, chapters: List<EntryChapter>)
}
