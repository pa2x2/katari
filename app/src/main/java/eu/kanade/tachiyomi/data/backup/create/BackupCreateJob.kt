package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import app.katari.backup.notification.BackupNotifier
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.destination.BackupDeliveries
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.toResult

/** Makes a backup: an automatic one for the destinations automatic backups go to, or one the user started. */
class BackupCreateJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    @Inject
    private lateinit var notifier: BackupNotifier

    @Inject
    private lateinit var deliveries: BackupDeliveries

    override suspend fun doWork(): Result {
        context.appGraph.inject(this)
        if (inputData.getBoolean(IS_AUTO_BACKUP_KEY, true)) {
            return deliveries.backUpAutomatically(beforeBackup = { setForegroundSafely() }).toResult()
        }
        val input = backupCreateInputOf(inputData) ?: return Result.failure()
        setForegroundSafely()
        return deliveries.backUpManually(input.target, input.options).toResult()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = context.appGraph.notificationPoster.foreground(
        BackupNotifier.BACKUP_PROGRESS,
        notifier.backupProgress(BackupCreationProgress.Preparing),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )

    companion object {
        internal const val IS_AUTO_BACKUP_KEY = "is_auto_backup"
    }
}
