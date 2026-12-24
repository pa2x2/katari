package tachiyomi.domain.entry.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.QueuedChapterWork

/** The active profile's queue of chapters for every kind of background work, in one processing order. */
interface EntryChapterWorkQueueRepository {

    suspend fun getAll(): List<QueuedChapterWork>

    fun subscribeAll(): Flow<List<QueuedChapterWork>>

    /** What is queued for [chapterIds], whichever profile they belong to. */
    suspend fun getByChapters(chapterIds: Collection<Long>): List<QueuedChapterWork>

    /** The chapters of every profile that wait for their download: downloads go on while another profile is open. */
    fun subscribeWaitingForDownload(): Flow<List<QueuedChapterWork>>

    /** The failed chapters of every profile. */
    fun subscribeFailed(): Flow<List<QueuedChapterWork>>

    /**
     * Queues [chapterIds] of [entryId] for [kind] in [state], after the rest of the queue or, when [first], before it.
     * Chapters already queued for [kind] are queued again with the new setup and [failure].
     */
    suspend fun enqueue(
        kind: String,
        entryId: Long,
        chapterIds: List<Long>,
        state: QueuedChapterWork.State,
        setup: String?,
        first: Boolean,
        queuedAt: Long,
        failure: String? = null,
    )

    suspend fun setState(kind: String, chapterId: Long, state: QueuedChapterWork.State, failure: String? = null)

    /** Moves [chapterIds] of [kind] ahead of the rest of the queue, keeping their order. */
    suspend fun moveToFront(kind: String, chapterIds: List<Long>)

    suspend fun delete(kind: String, chapterIds: Collection<Long>)
}
