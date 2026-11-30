package app.katari.desktop.backup

import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.destination.BackupDeliveries
import eu.kanade.tachiyomi.data.backup.destination.BackupDelivery
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.domain.backup.model.BackupTarget
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.backup.service.BackupRestoreRunner
import tachiyomi.domain.work.WorkBackoff
import tachiyomi.domain.work.WorkOutcome
import tachiyomi.i18n.localized.stringResource
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Creates backups as [InProcessWork]: the ones the user starts, one at a time, and the automatic ones at the backup
 * interval while the app is open, the one the app missed while closed at the next launch (D019). Each backup
 * destination's delivery is work of its own, so one that waits or retries never holds up another. As on Android,
 * backups show their progress through [notifier], and only the user's tell how they ended.
 */
@Inject
@SingleIn(AppScope::class)
class DesktopBackupCreateSchedule(
    private val work: InProcessWork,
    private val deliveries: BackupDeliveries,
    private val backupPreferences: BackupPreferences,
    // Restoring sets up the automatic backups again, which this does.
    private val restoreRunner: Lazy<BackupRestoreRunner>,
    private val notifier: DesktopBackupNotifier,
) : BackupCreateSchedule, ResumableWork {
    override val isAutomaticBackupOffered: Boolean = true

    override val kinds: Set<String> = setOf(NAME_AUTOMATIC, NAME_MANUAL, NAME_DELIVERY)

    override suspend fun setupTask(prefInterval: Int?) {
        val interval = prefInterval ?: backupPreferences.backupInterval.get()
        if (interval > 0) {
            work.schedulePeriodic(
                NAME_AUTOMATIC,
                interval.hours,
                InProcessWorkRequest(resumeAs = NAME_AUTOMATIC, backoff = BACKOFF) { backUpAutomatically() },
            )
        } else {
            work.cancelPeriodic(NAME_AUTOMATIC)
        }
    }

    override fun startNow(target: BackupTarget, options: BackupOptions) {
        work.enqueue(
            NAME_MANUAL,
            ExistingWorkPolicy.Keep,
            InProcessWorkRequest(resumeAs = NAME_MANUAL, input = BackupCreateInput.encode(target, options)) {
                backUp(target, options)
                WorkOutcome.Done
            },
        )
    }

    override suspend fun isManualBackupRunning(): Boolean = work.currentWorks(NAME_MANUAL).any { it.isRunning }

    override fun deliver(destinationId: String, needsNetwork: Boolean) {
        // Each delivery takes the newest backup, so a newer one replaces one still waiting or taking an older one
        work.enqueue(
            "$NAME_DELIVERY:$destinationId",
            ExistingWorkPolicy.Replace,
            InProcessWorkRequest(
                resumeAs = NAME_DELIVERY,
                input = mapOf(KEY_DESTINATION to destinationId, KEY_NETWORK to needsNetwork.toString()),
                requiresNetwork = needsNetwork,
                backoff = BACKOFF,
            ) { deliverTo(destinationId) },
        )
    }

    override suspend fun resume(kind: String, input: Map<String, String>) {
        when (kind) {
            NAME_AUTOMATIC -> setupTask()
            NAME_MANUAL -> BackupCreateInput.decode(input)?.let { (target, options) -> startNow(target, options) }
            NAME_DELIVERY -> input[KEY_DESTINATION]?.let { deliver(it, input[KEY_NETWORK].toBoolean()) }
        }
    }

    private suspend fun backUpAutomatically(): WorkOutcome {
        if (restoreRunner.value.isRunning()) return WorkOutcome.RetryLater
        return try {
            deliveries.backUpAutomatically(notifier::showBackupProgress)
        } finally {
            notifier.withdrawBackupProgress()
        }
    }

    private suspend fun deliverTo(destinationId: String): WorkOutcome {
        val delivery = try {
            deliveries.deliver(destinationId, notifier::showBackupProgress)
        } finally {
            notifier.withdrawBackupProgress()
        }
        when (delivery) {
            is BackupDelivery.Delivered -> {
                notifier.withdrawDestinationNotice(delivery.destination)
                if (delivery.backup.isManual) {
                    notifier.showBackupSaved(stringResource(delivery.destination.name))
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
        return delivery.outcome
    }

    private suspend fun backUp(target: BackupTarget, options: BackupOptions) {
        try {
            val document = deliveries.backUpManually(target, options, notifier::showBackupProgress)
            if (document != null) {
                logcat(LogPriority.INFO) { "Created the backup ${document.value}" }
                notifier.showBackupComplete(document)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Creating the backup failed" }
            notifier.showBackupError(e.message)
        } finally {
            notifier.withdrawBackupProgress()
        }
    }

    private companion object {
        // The names of Android's backup work
        const val NAME_AUTOMATIC = "BackupCreator"
        const val NAME_MANUAL = "$NAME_AUTOMATIC:manual"
        const val NAME_DELIVERY = "BackupDelivery"

        const val KEY_DESTINATION = "destination"
        const val KEY_NETWORK = "needs_network"

        val BACKOFF = WorkBackoff(initialDelay = 10.minutes)
    }
}
