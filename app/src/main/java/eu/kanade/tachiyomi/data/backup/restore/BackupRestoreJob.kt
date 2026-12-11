package eu.kanade.tachiyomi.data.backup.restore

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import app.katari.backup.notification.BackupNotifier
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.toResult

class BackupRestoreJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    @Inject
    private lateinit var notifier: BackupNotifier

    @Inject
    private lateinit var backupRestorerFactory: BackupRestorer.Factory

    override suspend fun doWork(): Result {
        context.appGraph.inject(this)
        val input = backupRestoreInputOf(inputData) ?: return Result.failure()
        setForegroundSafely()
        return backupRestorerFactory.create(notifier, input.sync).restore(input.uri, input.options).toResult()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = context.appGraph.notificationPoster.foreground(
        BackupNotifier.RESTORE_PROGRESS,
        notifier.restoreProgress("", 0, 100, backupRestoreInputOf(inputData)?.sync ?: false),
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )
}
