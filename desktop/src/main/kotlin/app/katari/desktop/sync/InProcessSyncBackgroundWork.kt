package app.katari.desktop.sync

import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import app.katari.sync.client.trigger.SyncBackgroundRun
import app.katari.sync.client.trigger.SyncBackgroundWork
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.BACKOFF
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.HAND_OFF_WORK_NAME
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.LONG_RUN_WORK_NAME
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.PERIODIC_WORK_NAME
import app.katari.sync.client.trigger.SyncBackgroundWork.Companion.RETRY_WORK_NAME
import app.katari.sync.ui.notice.SyncNotifications
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Duration

/**
 * Sync's background work as [InProcessWork], which runs while the app is open: the periodic sync, a hand-off or retry
 * that a quit cut short runs again at the next launch, and a long run, whose progress shows in a notification and
 * which the app asks about before quitting cuts it short. A desktop has no battery saver that asks apps to hold back.
 *
 * [run] is a function because [SyncBackgroundRun] itself needs this work.
 */
@Inject
@SingleIn(AppScope::class)
class InProcessSyncBackgroundWork(
    private val work: InProcessWork,
    private val run: () -> SyncBackgroundRun,
    private val notifications: SyncNotifications,
) : SyncBackgroundWork, ResumableWork {
    override val kinds: Set<String> = setOf(PERIODIC_WORK_NAME, HAND_OFF_WORK_NAME, RETRY_WORK_NAME, LONG_RUN_WORK_NAME)

    // The app runs on in the tray, its live channel open, until the person quits it
    override fun keepConnected(connected: Boolean) = Unit

    override suspend fun schedulePeriodic(enabled: Boolean, every: Duration) {
        if (!enabled) {
            work.cancelPeriodic(PERIODIC_WORK_NAME)
            return
        }
        val request = InProcessWorkRequest(resumeAs = PERIODIC_WORK_NAME, requiresNetwork = true) { run().periodic() }
        work.schedulePeriodic(PERIODIC_WORK_NAME, every, request)
    }

    override fun handOff() {
        val request = InProcessWorkRequest(
            resumeAs = HAND_OFF_WORK_NAME,
            requiresNetwork = true,
            backoff = BACKOFF,
        ) { run().handOff() }
        work.enqueue(HAND_OFF_WORK_NAME, ExistingWorkPolicy.Replace, request)
    }

    // The app runs on and hears of the network it moves to
    override fun handOffOnWifi() = Unit

    override fun retry() {
        val request = InProcessWorkRequest(resumeAs = RETRY_WORK_NAME, requiresNetwork = true, backoff = BACKOFF) {
            run().retry()
        }
        work.enqueue(RETRY_WORK_NAME, ExistingWorkPolicy.Keep, request)
    }

    // The run itself waits for Wi-Fi where a first download must (D022); the work only needs a network
    override fun longRun(onMetered: Boolean) {
        val request = InProcessWorkRequest(resumeAs = LONG_RUN_WORK_NAME, requiresNetwork = true, backoff = BACKOFF) {
            try {
                run().longRun(notifications::showLongRun)
            } finally {
                notifications.withdrawLongRun()
            }
        }
        work.enqueue(LONG_RUN_WORK_NAME, ExistingWorkPolicy.Keep, request)
    }

    override fun dropLongRun() = work.cancel(LONG_RUN_WORK_NAME)

    // They are sent while the app runs, as long as it stays in the tray, and go on from there when it starts again
    override fun sendLocalTitles() = Unit

    override fun dropLocalTitles() = Unit

    override fun allowsBackgroundSync(): Boolean = true

    override suspend fun resume(kind: String, input: Map<String, String>) {
        when (kind) {
            HAND_OFF_WORK_NAME -> handOff()
            RETRY_WORK_NAME -> retry()
            // The triggers schedule these again once the app starts, the long run while the stage still asks for it.
            PERIODIC_WORK_NAME, LONG_RUN_WORK_NAME -> Unit
        }
    }
}
