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
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/** Makes a backup: an automatic one for the destinations automatic backups go to, or one the user started. */
class BackupCreateJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    @Inject
    private lateinit var notifier: BackupNotifier

    @Inject
    private lateinit var deliveries: BackupDeliveries

    override suspend fun doWork(): Result {
        context.appGraph.inject(this)

        val isAutoBackup = inputData.getBoolean(IS_AUTO_BACKUP_KEY, true)

        setForegroundSafely()

        return try {
            if (isAutoBackup) {
                deliveries.backUpAutomatically(notifier::showBackupProgress).toResult()
            } else {
                val input = backupCreateInputOf(inputData) ?: return Result.failure()
                deliveries.backUpManually(input.target, input.options, notifier::showBackupProgress)
                    ?.let(notifier::showBackupComplete)
                Result.success()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            if (!isAutoBackup) notifier.showBackupError(e.message)
            Result.failure()
        } finally {
            notifier.withdrawBackupProgress()
        }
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
