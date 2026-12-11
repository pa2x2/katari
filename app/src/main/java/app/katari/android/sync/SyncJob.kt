package app.katari.android.sync

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import app.katari.sync.client.trigger.SyncBackgroundRun
import app.katari.sync.ui.notice.SyncNotifications
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.toResult
import kotlinx.coroutines.flow.first

/**
 * Runs [SyncBackgroundRun] for WorkManager, as the periodic sync, the hand-off, the retry or the long run its input
 * names. A long run goes in the foreground, showing its progress as it goes.
 */
class SyncJob(context: Context, workerParams: WorkerParameters) : CoroutineWorker(context, workerParams) {

    private val graph = context.appGraph
    private val run = graph.syncBackgroundRun
    private val notifications = graph.syncNotifications

    override suspend fun doWork(): Result {
        val outcome = when (inputData.getString(KIND)) {
            HAND_OFF -> run.handOff()
            RETRY -> run.retry()
            LONG_RUN -> {
                setForegroundSafely()
                try {
                    run.longRun(notifications::showLongRun)
                } finally {
                    notifications.withdrawLongRun()
                }
            }
            else -> run.periodic()
        }
        return outcome.toResult()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = graph.notificationPoster.foreground(
        SyncNotifications.LONG_RUN,
        notifications.longRun(graph.syncStatusFlow.status().first()),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )

    companion object {
        const val KIND = "kind"
        const val PERIODIC = "periodic"
        const val HAND_OFF = "handOff"
        const val RETRY = "retry"
        const val LONG_RUN = "longRun"
    }
}
