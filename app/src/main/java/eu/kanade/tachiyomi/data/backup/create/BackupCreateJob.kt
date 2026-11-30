package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.destination.BackupDeliveries
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.service.BackupRestoreRunner
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.domain.work.WorkOutcome

/** Makes a backup: an automatic one for the destinations automatic backups go to, or one the user started. */
class BackupCreateJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    @Inject
    private lateinit var notifier: BackupNotifier

    @Inject
    private lateinit var backupCreatorFactory: BackupCreator.Factory

    @Inject
    private lateinit var restoreRunner: BackupRestoreRunner

    @Inject
    private lateinit var deliveries: BackupDeliveries

    override suspend fun doWork(): Result {
        context.appGraph.inject(this)

        val isAutoBackup = inputData.getBoolean(IS_AUTO_BACKUP_KEY, true)

        if (isAutoBackup && restoreRunner.isRunning()) return Result.retry()

        setForegroundSafely()

        return try {
            if (isAutoBackup) {
                when (deliveries.backUpAutomatically(notifier::showBackupProgress)) {
                    WorkOutcome.Done -> Result.success()
                    WorkOutcome.RetryLater -> Result.retry()
                    WorkOutcome.Failed -> Result.failure()
                }
            } else {
                backUpManually()
            }
        } finally {
            context.cancelNotification(Notifications.ID_BACKUP_PROGRESS)
        }
    }

    private suspend fun backUpManually(): Result {
        val options = inputData.getBooleanArray(OPTIONS_KEY)
            ?.let { BackupOptions.fromBooleanArray(it, inputData.getLongArray(PROFILES_KEY)?.toSet()) }
            ?: BackupOptions()
        return try {
            val destination = inputData.getString(DESTINATION_KEY)
            if (destination != null) {
                // Its delivery says how it ended
                deliveries.backUpInto(destination, options, notifier::showBackupProgress)
            } else {
                val location = inputData.getString(LOCATION_URI_KEY)?.let(::DocumentUri) ?: return Result.failure()
                val created = backupCreatorFactory.create(notifier::showBackupProgress).backup(location, options)
                notifier.showBackupComplete(created.uri)
            }
            Result.success()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            notifier.showBackupError(e.message)
            Result.failure()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return ForegroundInfo(
            Notifications.ID_BACKUP_PROGRESS,
            notifier.backupProgressNotification(BackupCreationProgress.Preparing),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }

    companion object {
        internal const val IS_AUTO_BACKUP_KEY = "is_auto_backup" // Boolean
        internal const val LOCATION_URI_KEY = "location_uri" // String
        internal const val DESTINATION_KEY = "destination" // String, a backup destination's id
        internal const val OPTIONS_KEY = "options" // BooleanArray
        internal const val PROFILES_KEY = "profiles" // LongArray, absent to include every profile
    }
}
