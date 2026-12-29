package eu.kanade.tachiyomi.data.library

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import eu.kanade.tachiyomi.util.system.toResult

/**
 * Runs on a profile's [AndroidLibraryUpdateSchedule] and queues that profile's automatic update, or with
 * [KEY_UNLOCK_CHECK] its unlock check.
 */
class LibraryAutoUpdateTrigger(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val profileId = inputData.getLong(KEY_PROFILE, -1L).takeIf { it >= 0L } ?: return Result.failure()
        val queue = context.appGraph.libraryUpdateQueue
        if (inputData.getBoolean(KEY_UNLOCK_CHECK, false)) return queue.startUnlockCheck(profileId).toResult()
        queue.startAutomatic(profileId)
        return Result.success()
    }

    companion object {
        internal const val KEY_PROFILE = "profile"
        internal const val KEY_UNLOCK_CHECK = "unlock_check"
    }
}
