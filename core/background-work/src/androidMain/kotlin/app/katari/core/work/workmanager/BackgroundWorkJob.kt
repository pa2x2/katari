package app.katari.core.work.workmanager

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * The one worker of the app, which runs every kind of background work. WorkManager keeps its full name with the work,
 * so it is never renamed or moved.
 *
 * @property retired the worker it was queued under, for work an earlier version queued.
 */
class BackgroundWorkJob internal constructor(
    context: Context,
    parameters: WorkerParameters,
    private val work: WorkManagerWork,
    internal val retired: RetiredWorker?,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = work.run(this)
}
