package app.katari.entry.interactions.chapterwork.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.core.metro.metroGraph
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Runs [EntryChapterWorkRun] as a foreground worker, with an ongoing notification of the chapter being worked on or of
 * what the queue waits for. It ends once no kind has chapters it may work on.
 */
class EntryChapterWorkJob(context: Context, workerParams: WorkerParameters) : CoroutineWorker(context, workerParams) {

    private val dependencies by lazy {
        applicationContext.metroGraph<EntryChapterWorkerGraph>().entryChapterWorkerDependencies
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = dependencies.foreground.info()

    override suspend fun doWork(): Result {
        dependencies.run.run(
            onPending = {
                try {
                    setForeground(dependencies.foreground.info())
                } catch (error: IllegalStateException) {
                    logcat(LogPriority.ERROR, error) { "Not allowed to foreground chapter work" }
                }
            },
        )
        return Result.success()
    }
}

/** How the chapter work runs in the foreground: under the progress notification, which the app posts. */
fun interface EntryChapterWorkForeground {
    fun info(): ForegroundInfo
}
