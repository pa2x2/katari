package tachiyomi.data.history

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.history.activity.HistoryActivityRecorder
import tachiyomi.data.history.activity.HistoryCompletionRecorder
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryUpdate
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.model.activity.HistoryActivityUpdate
import tachiyomi.domain.history.model.activity.HistoryCompletionUpdate
import tachiyomi.domain.history.repository.HistoryRepository

@OptIn(ExperimentalCoroutinesApi::class)
@Inject
@SingleIn(AppScope::class)
class HistoryRepositoryImpl(
    private val handler: DatabaseHandler,
    private val profileProvider: ActiveProfileProvider,
    private val activityRecorder: HistoryActivityRecorder = HistoryActivityRecorder(handler),
    private val completionRecorder: HistoryCompletionRecorder = HistoryCompletionRecorder(handler),
) : HistoryRepository {

    override fun getHistory(query: String): Flow<List<HistoryWithRelations>> {
        return profileProvider.activeProfileIdFlow.flatMapLatest { profileId ->
            getHistory(query, profileId)
        }
    }

    override fun getHistory(query: String, profileId: Long): Flow<List<HistoryWithRelations>> {
        return handler.subscribeToList {
            historyViewQueries.history(profileId, query, HistoryMapper::mapHistoryWithRelations)
        }
    }

    override suspend fun getLastHistory(): HistoryWithRelations? {
        return handler.awaitOneOrNull {
            historyViewQueries.getLatestHistory(profileProvider.activeProfileId, HistoryMapper::mapHistoryWithRelations)
        }
    }

    override suspend fun getTotalReadDuration(): Long {
        return handler.awaitOne { historyQueries.getReadDuration(profileProvider.activeProfileId) }
    }

    override suspend fun getHistoryByEntryId(entryId: Long): List<History> {
        return handler.awaitList {
            historyQueries.getHistoryByEntryId(entryId, HistoryMapper::mapHistory)
        }
    }

    override suspend fun resetHistoryByEntryId(entryId: Long) {
        try {
            handler.await { historyQueries.resetHistoryByEntryId(entryId) }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, throwable = e)
        }
    }

    override suspend fun clearHistory(clearStatistics: Boolean): Boolean {
        return try {
            val profileId = profileProvider.activeProfileId
            handler.await(inTransaction = true) {
                if (clearStatistics) {
                    historyQueries.removeAllHistory(profileId)
                    activityQueries.deleteActivityByProfile(profileId)
                    activityQueries.deleteCompletionEventsByProfile(profileId)
                    activityQueries.resetStatisticsEpoch(profileId, System.currentTimeMillis())
                } else {
                    historyQueries.resetAllHistory(profileId)
                }
            }
            true
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, throwable = e)
            false
        }
    }

    override suspend fun upsertHistory(historyUpdate: HistoryUpdate) {
        try {
            handler.await(inTransaction = true) {
                val entryId =
                    chaptersQueries.getChapterById(historyUpdate.chapterId).awaitAsOneOrNull()?.entry_id
                        ?: return@await
                historyQueries.upsertUpdate(
                    historyUpdate.readAt,
                    historyUpdate.sessionReadDuration,
                    historyUpdate.chapterId,
                )
                historyQueries.upsertInsert(
                    entryId,
                    historyUpdate.chapterId,
                    historyUpdate.readAt,
                    historyUpdate.sessionReadDuration,
                )
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, throwable = e)
        }
    }

    override suspend fun recordActivity(activityUpdate: HistoryActivityUpdate) {
        try {
            activityRecorder.record(activityUpdate)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, throwable = e)
        }
    }

    override suspend fun recordCompletion(completionUpdate: HistoryCompletionUpdate) {
        try {
            completionRecorder.record(completionUpdate)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, throwable = e)
        }
    }

    override suspend fun recordCompletions(completionUpdates: List<HistoryCompletionUpdate>) {
        try {
            completionRecorder.recordAll(completionUpdates)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, throwable = e)
        }
    }
}
