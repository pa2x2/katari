package eu.kanade.tachiyomi.data.backup.create

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.workDataOf
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.enqueueUniquePeriodicWorkFromCurrentClock
import eu.kanade.tachiyomi.util.system.isRunning
import eu.kanade.tachiyomi.util.system.setBackoffCriteria
import eu.kanade.tachiyomi.util.system.workManager
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.AUTOMATIC_WORK_NAME
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.BACKOFF
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.DELIVERY_WORK_NAME
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.MANUAL_WORK_NAME
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.deliveryWorkName
import tachiyomi.domain.backup.service.BackupPreferences
import java.util.concurrent.TimeUnit

@Inject
class AndroidBackupCreateSchedule(
    private val application: Application,
    private val backupPreferences: BackupPreferences,
) : BackupCreateSchedule {
    override val isAutomaticBackupOffered: Boolean = true

    override suspend fun isManualBackupRunning(): Boolean {
        return application.workManager.isRunning(MANUAL_WORK_NAME)
    }

    override suspend fun setupTask(prefInterval: Int?) {
        val interval = prefInterval ?: backupPreferences.backupInterval.get()
        if (interval > 0) {
            val constraints = Constraints(
                requiresBatteryNotLow = true,
            )

            val request = PeriodicWorkRequestBuilder<BackupCreateJob>(
                interval.toLong(),
                TimeUnit.HOURS,
                10,
                TimeUnit.MINUTES,
            )
                .setBackoffCriteria(BACKOFF)
                .addTag(AUTOMATIC_WORK_NAME)
                .setConstraints(constraints)
                .setInputData(workDataOf(BackupCreateJob.IS_AUTO_BACKUP_KEY to true))
                .build()

            application.workManager.enqueueUniquePeriodicWorkFromCurrentClock(
                AUTOMATIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        } else {
            application.workManager.cancelUniqueWork(AUTOMATIC_WORK_NAME)
        }
    }

    override fun startNow(target: BackupTarget, options: BackupOptions) {
        val inputData = workDataOf(
            BackupCreateJob.IS_AUTO_BACKUP_KEY to false,
            BackupCreateJob.LOCATION_URI_KEY to (target as? BackupTarget.Document)?.uri?.value,
            BackupCreateJob.DESTINATION_KEY to (target as? BackupTarget.Destination)?.id,
            BackupCreateJob.OPTIONS_KEY to options.asBooleanArray(),
            BackupCreateJob.PROFILES_KEY to options.profileIds?.toLongArray(),
        )
        val request = OneTimeWorkRequestBuilder<BackupCreateJob>()
            .addTag(MANUAL_WORK_NAME)
            .setInputData(inputData)
            .build()
        application.workManager.enqueueUniqueWork(MANUAL_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    override fun deliver(destinationId: String, needsNetwork: Boolean) {
        val request = OneTimeWorkRequestBuilder<BackupDeliveryJob>()
            .addTag(DELIVERY_WORK_NAME)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (needsNetwork) NetworkType.CONNECTED else NetworkType.NOT_REQUIRED)
                    .build(),
            )
            .setBackoffCriteria(BACKOFF)
            .setInputData(workDataOf(BackupDeliveryJob.DESTINATION_KEY to destinationId))
            .build()
        // Each delivery takes the newest backup, so a newer one replaces one still waiting or taking an older one
        application.workManager.enqueueUniqueWork(
            deliveryWorkName(destinationId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
