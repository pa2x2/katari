package eu.kanade.tachiyomi.data.library

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.library.notification.LibraryUpdateNotifier
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.toResult

/** Runs [LibraryMetadataUpdater] in the foreground for the profile [AndroidMetadataUpdateRunner] started it for. */
class MetadataUpdateJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    @Inject
    private lateinit var runner: AndroidMetadataUpdateRunner

    @Inject
    private lateinit var updater: LibraryMetadataUpdater

    @Inject
    private lateinit var notifier: LibraryUpdateNotifier

    init {
        context.appGraph.inject(this)
    }

    override suspend fun doWork(): Result {
        setForegroundSafely()
        return updater.update(runner.profileIdOf(inputData)).toResult()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return context.appGraph.notificationPoster.foreground(
            LibraryUpdateNotifier.PROGRESS,
            notifier.startingMetadataProgress(runner.profileIdOf(inputData)),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }
}
