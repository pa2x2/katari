package tachiyomi.domain.history.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryUpdate
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.model.activity.HistoryActivityUpdate
import tachiyomi.domain.history.model.activity.HistoryCompletionUpdate

interface HistoryRepository {

    fun getHistory(query: String): Flow<List<HistoryWithRelations>>

    fun getHistory(query: String, profileId: Long): Flow<List<HistoryWithRelations>>

    suspend fun getLastHistory(): HistoryWithRelations?

    suspend fun getTotalReadDuration(): Long

    suspend fun getHistoryByEntryId(entryId: Long): List<History>

    suspend fun resetHistoryByEntryId(entryId: Long)

    /** Takes every title off the History list; Statistics and recaps start again only with [clearStatistics]. */
    suspend fun clearHistory(clearStatistics: Boolean): Boolean

    suspend fun upsertHistory(historyUpdate: HistoryUpdate)

    /** Atomically records legacy History duration and its detailed, idempotent activity checkpoint. */
    suspend fun recordActivity(activityUpdate: HistoryActivityUpdate)

    suspend fun recordCompletion(completionUpdate: HistoryCompletionUpdate)

    suspend fun recordCompletions(completionUpdates: List<HistoryCompletionUpdate>)
}
