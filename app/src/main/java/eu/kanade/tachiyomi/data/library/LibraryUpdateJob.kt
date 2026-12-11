package eu.kanade.tachiyomi.data.library

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.library.notification.LibraryUpdateNotifier
import eu.kanade.tachiyomi.data.library.queue.WorkChainLibraryUpdateQueue
import eu.kanade.tachiyomi.util.system.setForegroundSafely

/** One update of the [AndroidLibraryUpdateWorkChain], which runs in the foreground. */
class LibraryUpdateJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    @Inject
    private lateinit var chain: AndroidLibraryUpdateWorkChain

    @Inject
    private lateinit var queue: WorkChainLibraryUpdateQueue

    @Inject
    private lateinit var notifier: LibraryUpdateNotifier

    init {
        context.appGraph.inject(this)
    }

    override suspend fun doWork(): Result {
        chain.runChained(id, inputData, tags) { input ->
            queue.runUpdate(
                id.toString(),
                input,
                onProgress = { progress -> setProgress(chain.progressData(progress)) },
                onScoped = { setForegroundSafely() },
            )
        }
        // A failure would fail every update queued behind this one in the chain.
        return Result.success()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return context.appGraph.notificationPoster.foreground(
            LibraryUpdateNotifier.PROGRESS,
            notifier.startingProgress(chain.profileIdOf(inputData)),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }
}
