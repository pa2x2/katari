package app.katari.entry.interactions.translate.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.core.metro.metroGraph
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Runs [EntryTranslateRun] as a foreground worker, with an ongoing notification of the chapter being translated or of
 * what the queue waits for. Pausing the queue ends it until the queue is resumed.
 */
class EntryTranslateJob(context: Context, workerParams: WorkerParameters) : CoroutineWorker(context, workerParams) {

    private val dependencies by lazy {
        applicationContext.metroGraph<EntryTranslateWorkerGraph>().entryTranslateWorkerDependencies
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = dependencies.foreground.info()

    override suspend fun doWork(): Result {
        dependencies.run.run(
            onPending = {
                try {
                    setForeground(dependencies.foreground.info())
                } catch (error: IllegalStateException) {
                    logcat(LogPriority.ERROR, error) { "Not allowed to foreground translation worker" }
                }
            },
        )
        return Result.success()
    }
}

/** How the translation worker runs in the foreground: under the progress notification, which the app posts. */
fun interface EntryTranslateForeground {
    fun info(): ForegroundInfo
}
