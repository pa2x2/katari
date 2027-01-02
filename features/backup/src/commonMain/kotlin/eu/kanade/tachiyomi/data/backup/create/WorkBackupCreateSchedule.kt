package eu.kanade.tachiyomi.data.backup.create

import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.WorkNetwork
import app.katari.core.work.isRunning
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.AUTOMATIC_WORK_NAME
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.BACKOFF
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.DELIVERY_WORK_NAME
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.MANUAL_WORK_NAME
import tachiyomi.domain.backup.service.BackupPreferences
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Backups as [BackgroundWork]: the ones the user starts, one at a time, and the automatic ones at the backup interval.
 * Each backup destination's delivery is work of its own, so one that waits or retries never holds up another.
 */
@Inject
@ContributesBinding(AppScope::class)
class WorkBackupCreateSchedule(
    private val work: BackgroundWork,
    private val backupPreferences: BackupPreferences,
) : BackupCreateSchedule {
    override suspend fun setupTask(prefInterval: Int?) {
        val interval = prefInterval ?: backupPreferences.backupInterval.get()
        if (interval <= 0) {
            work.cancel(AUTOMATIC_WORK_NAME)
            return
        }
        work.schedulePeriodic(
            AUTOMATIC_WORK_NAME,
            interval.hours,
            BackgroundWorkRequest(kind = AUTOMATIC_WORK_NAME, batteryNotLow = true, backoff = BACKOFF),
            flex = 10.minutes,
        )
    }

    override fun startNow(target: BackupTarget, options: BackupOptions) {
        val request = BackgroundWorkRequest(
            kind = MANUAL_WORK_NAME,
            input = BackupCreateInput(target, options).encode(),
        )
        work.enqueue(MANUAL_WORK_NAME, ExistingWorkPolicy.Keep, request)
    }

    override suspend fun isManualBackupRunning(): Boolean = work.isRunning(MANUAL_WORK_NAME)

    override fun deliver(destinationId: String, needsNetwork: Boolean) {
        val request = BackgroundWorkRequest(
            kind = DELIVERY_WORK_NAME,
            input = BackupDeliveryTask.inputOf(destinationId),
            network = WorkNetwork.Any.takeIf { needsNetwork },
            backoff = BACKOFF,
        )
        // Each delivery takes the newest backup, so a newer one replaces one still waiting or taking an older one
        work.enqueue("$DELIVERY_WORK_NAME:$destinationId", ExistingWorkPolicy.Replace, request)
    }
}
