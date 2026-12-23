package app.katari.entry.interactions.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.core.metro.metroGraph
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import kotlin.time.Duration.Companion.seconds

/** Runs [EntryDownloadRun] as a foreground worker, with the download progress as its notification. */
class EntryDownloadJob(context: Context, workerParams: WorkerParameters) : CoroutineWorker(context, workerParams) {
    private val dependencies by lazy {
        applicationContext.metroGraph<EntryDownloadWorkerGraph>().entryDownloadWorkerDependencies
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = dependencies.foreground.info()

    override suspend fun doWork(): Result = coroutineScope {
        dependencies.run.run(
            onPending = {
                setForegroundSafely(dependencies.foreground.info())
                launch {
                    delay(FOREGROUND_POST_SECONDS.seconds)
                    dependencies.foreground.repost()
                }
            },
        )
        coroutineContext.cancelChildren()
        Result.success()
    }

    private companion object {
        // The service posts what it was given a moment after the call returns, over anything posted meanwhile
        const val FOREGROUND_POST_SECONDS = 1
    }
}

/** How the download worker runs in the foreground: under the progress notification, which the app posts. */
interface EntryDownloadForeground {
    fun info(): ForegroundInfo

    /** Posts the current progress again, in case an older one from [info] replaced it. */
    fun repost()
}

private suspend fun CoroutineWorker.setForegroundSafely(info: ForegroundInfo) {
    try {
        setForeground(info)
    } catch (error: IllegalStateException) {
        logcat(LogPriority.ERROR, error) { "Not allowed to foreground download worker" }
    }
}
