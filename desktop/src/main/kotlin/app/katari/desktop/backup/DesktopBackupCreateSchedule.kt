package app.katari.desktop.backup

import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.create.BackupCreateInput
import eu.kanade.tachiyomi.data.backup.destination.BackupDeliveries
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.AUTOMATIC_WORK_NAME
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.BACKOFF
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.DELIVERY_WORK_NAME
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.MANUAL_WORK_NAME
import tachiyomi.domain.backup.service.BackupCreateSchedule.Companion.deliveryWorkName
import tachiyomi.domain.backup.service.BackupPreferences
import kotlin.time.Duration.Companion.hours

/**
 * Creates backups as [InProcessWork]: the ones the user starts, one at a time, and the automatic ones at the backup
 * interval while the app is open, the one the app missed while closed at the next launch (D019). Each backup
 * destination's delivery is work of its own, so one that waits or retries never holds up another.
 */
@Inject
@SingleIn(AppScope::class)
class DesktopBackupCreateSchedule(
    private val work: InProcessWork,
    private val deliveries: BackupDeliveries,
    private val backupPreferences: BackupPreferences,
) : BackupCreateSchedule, ResumableWork {
    override val isAutomaticBackupOffered: Boolean = true

    override val kinds: Set<String> = setOf(AUTOMATIC_WORK_NAME, MANUAL_WORK_NAME, DELIVERY_WORK_NAME)

    override suspend fun setupTask(prefInterval: Int?) {
        val interval = prefInterval ?: backupPreferences.backupInterval.get()
        if (interval > 0) {
            work.schedulePeriodic(
                AUTOMATIC_WORK_NAME,
                interval.hours,
                InProcessWorkRequest(resumeAs = AUTOMATIC_WORK_NAME, backoff = BACKOFF) {
                    deliveries.backUpAutomatically()
                },
            )
        } else {
            work.cancelPeriodic(AUTOMATIC_WORK_NAME)
        }
    }

    override fun startNow(target: BackupTarget, options: BackupOptions) {
        work.enqueue(
            MANUAL_WORK_NAME,
            ExistingWorkPolicy.Keep,
            InProcessWorkRequest(resumeAs = MANUAL_WORK_NAME, input = BackupCreateInput(target, options).encode()) {
                deliveries.backUpManually(target, options)
            },
        )
    }

    override suspend fun isManualBackupRunning(): Boolean = work.currentWorks(MANUAL_WORK_NAME).any { it.isRunning }

    override fun deliver(destinationId: String, needsNetwork: Boolean) {
        // Each delivery takes the newest backup, so a newer one replaces one still waiting or taking an older one
        work.enqueue(
            deliveryWorkName(destinationId),
            ExistingWorkPolicy.Replace,
            InProcessWorkRequest(
                resumeAs = DELIVERY_WORK_NAME,
                input = mapOf(KEY_DESTINATION to destinationId, KEY_NETWORK to needsNetwork.toString()),
                requiresNetwork = needsNetwork,
                backoff = BACKOFF,
            ) { deliveries.deliver(destinationId) },
        )
    }

    override suspend fun resume(kind: String, input: Map<String, String>) {
        when (kind) {
            AUTOMATIC_WORK_NAME -> setupTask()
            MANUAL_WORK_NAME -> BackupCreateInput.decode(input)?.let { startNow(it.target, it.options) }
            DELIVERY_WORK_NAME -> input[KEY_DESTINATION]?.let { deliver(it, input[KEY_NETWORK].toBoolean()) }
        }
    }

    private companion object {
        const val KEY_DESTINATION = "destination"
        const val KEY_NETWORK = "needs_network"
    }
}
