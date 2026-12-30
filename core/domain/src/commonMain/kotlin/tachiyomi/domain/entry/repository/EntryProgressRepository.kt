package tachiyomi.domain.entry.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.EntryChapterProgressSummary
import tachiyomi.domain.entry.model.EntryProgressState

interface EntryProgressRepository {
    suspend fun get(entryId: Long, contentKey: String, resourceKey: String): EntryProgressState?

    suspend fun getByEntryId(entryId: Long): List<EntryProgressState>

    suspend fun getByEntryIds(entryIds: Set<Long>): List<EntryProgressState> {
        return entryIds.flatMap { getByEntryId(it) }
    }

    /** Each of [entryIds] with chapter progress; the others are left out. */
    suspend fun getChapterProgressSummaries(entryIds: Set<Long>): Map<Long, EntryChapterProgressSummary>

    suspend fun getByChapterIds(chapterIds: Collection<Long>): List<EntryProgressState>

    fun getByEntryIdAsFlow(entryId: Long): Flow<List<EntryProgressState>>

    fun getByChapterIdAsFlow(chapterId: Long): Flow<List<EntryProgressState>>

    suspend fun upsert(state: EntryProgressState)

    suspend fun upsertAndSyncChild(state: EntryProgressState)

    suspend fun merge(state: EntryProgressState): EntryProgressState

    /** Merges all of [states] in one transaction, as a long series has thousands. */
    suspend fun mergeAndSyncChildren(states: List<EntryProgressState>)

    /** Writes [edit], made here just now, over the held state ([EntryProgressState.withEdit]). */
    suspend fun editAndSyncChild(edit: EntryProgressState): EntryProgressState

    suspend fun rekey(
        entryId: Long,
        chapterId: Long?,
        oldContentKey: String,
        oldResourceKey: String,
        newContentKey: String,
        newResourceKey: String,
    )
}
