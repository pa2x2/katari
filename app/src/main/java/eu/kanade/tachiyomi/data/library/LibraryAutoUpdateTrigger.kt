package eu.kanade.tachiyomi.data.library

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.library.update.model.LibraryUpdateStart

/** Runs on a profile's [AndroidLibraryUpdateSchedule] and queues that profile's automatic update. */
class LibraryAutoUpdateTrigger(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val profileId = inputData.getLong(KEY_PROFILE, -1L).takeIf { it >= 0L } ?: return Result.failure()
        if (context.appGraph.libraryUpdateQueue.startAutomatic(profileId) == LibraryUpdateStart.AlreadyQueued) {
            logcat(LogPriority.INFO) {
                "Skipping automatic library update of profile $profileId, one is already queued"
            }
        }
        return Result.success()
    }

    companion object {
        internal const val KEY_PROFILE = "profile"
    }
}
