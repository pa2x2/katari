package eu.kanade.tachiyomi.data.backup.restore

import android.app.Application
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.workDataOf
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.isRunning
import eu.kanade.tachiyomi.util.system.workManager
import tachiyomi.domain.backup.model.RestoreOptions
import tachiyomi.domain.backup.service.BackupRestoreRunner
import tachiyomi.domain.backup.service.BackupRestoreRunner.Companion.WORK_NAME
import tachiyomi.domain.storage.DocumentUri

@Inject
class AndroidBackupRestoreRunner(private val application: Application) : BackupRestoreRunner {
    override suspend fun isRunning(): Boolean {
        return application.workManager.isRunning(WORK_NAME)
    }

    override fun start(uri: DocumentUri, options: RestoreOptions, sync: Boolean) {
        val inputData = workDataOf(
            BackupRestoreJob.LOCATION_URI_KEY to uri.value,
            BackupRestoreJob.SYNC_KEY to sync,
            BackupRestoreJob.OPTIONS_KEY to options.asBooleanArray(),
            BackupRestoreJob.PROFILES_KEY to options.profileUuids?.toTypedArray(),
            BackupRestoreJob.ROLL_BACK_ACCOUNT_KEY to options.rollBackAccount,
            BackupRestoreJob.NEW_PROFILE_KEY to options.newProfileId,
        )
        val request = OneTimeWorkRequestBuilder<BackupRestoreJob>()
            .addTag(WORK_NAME)
            .setInputData(inputData)
            .build()
        application.workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    override fun stop() {
        application.workManager.cancelUniqueWork(WORK_NAME)
    }
}
