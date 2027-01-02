package app.katari.core.work.workmanager

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters

/** Creates [BackgroundWorkJob], also in place of the workers work was queued under by earlier versions. */
class BackgroundWorkerFactory(private val work: () -> WorkManagerWork) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? {
        val work = work()
        val retired = work.retired[workerClassName]
        if (retired == null && workerClassName != BackgroundWorkJob::class.java.name) return null
        return BackgroundWorkJob(appContext, workerParameters, work, retired)
    }
}
