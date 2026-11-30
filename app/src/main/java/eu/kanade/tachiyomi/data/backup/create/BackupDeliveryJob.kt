package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.katari.android.di.appGraph
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.destination.BackupDeliveries
import eu.kanade.tachiyomi.data.backup.destination.BackupDelivery
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.cancelNotification
import tachiyomi.domain.work.WorkOutcome
import tachiyomi.i18n.context.stringResource

/** Takes what waits for one backup destination there, as [BackupDeliveries.deliver] does; WorkManager retries it. */
class BackupDeliveryJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    @Inject
    private lateinit var notifier: BackupNotifier

    @Inject
    private lateinit var deliveries: BackupDeliveries

    override suspend fun doWork(): Result {
        context.appGraph.inject(this)
        val destination = inputData.getString(DESTINATION_KEY) ?: return Result.failure()

        val delivery = try {
            deliveries.deliver(destination, notifier::showBackupProgress)
        } finally {
            context.cancelNotification(Notifications.ID_BACKUP_PROGRESS)
        }
        when (delivery) {
            is BackupDelivery.Delivered -> {
                notifier.withdrawDestinationNotice(delivery.destination)
                if (delivery.backup.isManual) {
                    notifier.showBackupSaved(context.stringResource(delivery.destination.name))
                }
            }
            is BackupDelivery.Failed -> if (delivery.isManual) {
                notifier.showBackupError(delivery.message)
            } else {
                notifier.showDestinationFailed(delivery.destination, delivery.message)
            }
            is BackupDelivery.Waiting -> if (delivery.tellNow) {
                notifier.showDestinationWaiting(delivery.destination, delivery.reason)
            }
            BackupDelivery.Idle, BackupDelivery.Unreachable -> Unit
        }
        return when (delivery.outcome) {
            WorkOutcome.Done -> Result.success()
            WorkOutcome.RetryLater -> Result.retry()
            WorkOutcome.Failed -> Result.failure()
        }
    }

    companion object {
        internal const val DESTINATION_KEY = "destination" // String, the backup destination's id
    }
}
