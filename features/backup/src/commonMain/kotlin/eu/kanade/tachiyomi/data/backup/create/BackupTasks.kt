package eu.kanade.tachiyomi.data.backup.create

import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.WorkOutcome
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.StringKey
import eu.kanade.tachiyomi.data.backup.destination.BackupDeliveries
import tachiyomi.domain.backup.service.BackupCreateSchedule

/** Makes an automatic backup for the destinations automatic backups go to. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(BackupCreateSchedule.AUTOMATIC_WORK_NAME)
class AutomaticBackupTask(private val deliveries: BackupDeliveries) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome =
        deliveries.backUpAutomatically(beforeBackup = run::goForeground)
}

/** Makes the backup the user started. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(BackupCreateSchedule.MANUAL_WORK_NAME)
class ManualBackupTask(private val deliveries: BackupDeliveries) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        val input = BackupCreateInput.decode(run.input) ?: return WorkOutcome.Failed
        run.goForeground()
        return deliveries.backUpManually(input.target, input.options)
    }
}

/** Takes what waits for one backup destination there. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(BackupCreateSchedule.DELIVERY_WORK_NAME)
class BackupDeliveryTask(private val deliveries: BackupDeliveries) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        val destination = run.input[KEY_DESTINATION] ?: return WorkOutcome.Failed
        return deliveries.deliver(destination)
    }

    companion object {
        private const val KEY_DESTINATION = "destination"

        fun inputOf(destinationId: String): Map<String, String> = mapOf(KEY_DESTINATION to destinationId)
    }
}
