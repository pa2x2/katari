package app.katari.entry.interactions.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.core.metro.metroGraph
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/** Runs [EntryDownloadRun] as a foreground worker, with the download progress as its notification. */
class EntryDownloadJob(context: Context, workerParams: WorkerParameters) : CoroutineWorker(context, workerParams) {
    private val dependencies by lazy {
        applicationContext.metroGraph<EntryDownloadWorkerGraph>().entryDownloadWorkerDependencies
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = dependencies.foreground.info()

    override suspend fun doWork(): Result {
        dependencies.run.run(onPending = { setForegroundSafely(dependencies.foreground.info()) })
        return Result.success()
    }
}

/** How the download worker runs in the foreground: under the progress notification, which the app posts. */
fun interface EntryDownloadForeground {
    fun info(): ForegroundInfo
}

private suspend fun CoroutineWorker.setForegroundSafely(info: ForegroundInfo) {
    try {
        setForeground(info)
    } catch (error: IllegalStateException) {
        logcat(LogPriority.ERROR, error) { "Not allowed to foreground download worker" }
    }
}
