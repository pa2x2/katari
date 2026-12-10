package eu.kanade.tachiyomi.data.library

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph

/** Runs on a profile's [AndroidLibraryUpdateSchedule] and queues that profile's automatic update. */
class LibraryAutoUpdateTrigger(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val profileId = inputData.getLong(KEY_PROFILE, -1L).takeIf { it >= 0L } ?: return Result.failure()
        context.appGraph.libraryUpdateQueue.startAutomatic(profileId)
        return Result.success()
    }

    companion object {
        internal const val KEY_PROFILE = "profile"
    }
}
