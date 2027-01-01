package app.katari.sync.client.trigger

import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.WorkBackoff
import app.katari.core.work.WorkNetwork
import dev.zacsweers.metro.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Sync's runs when no screen asks for one (D021, D022), as [BackgroundWork] that calls [SyncBackgroundRun]. */
@Inject
class SyncBackgroundWork(private val work: BackgroundWork) {
    /** Runs [SyncBackgroundRun.periodic] about [every] while [enabled], or stops doing so. */
    suspend fun schedulePeriodic(enabled: Boolean, every: Duration) {
        if (!enabled) {
            work.cancel(PERIODIC_WORK_NAME)
            return
        }
        val request = BackgroundWorkRequest(kind = PERIODIC_WORK_NAME, network = WorkNetwork.Any)
        work.schedulePeriodic(PERIODIC_WORK_NAME, every, request)
    }

    /**
     * Runs [SyncBackgroundRun.handOff] as soon as there is a network, as work the platform lets finish when the app
     * leaves the foreground and runs again until it succeeds: what was read or watched just now goes to the account
     * even when the app is closed right after. It replaces an earlier hand-off that hasn't finished, as it sends
     * everything that one would have.
     */
    fun handOff() = enqueue(HAND_OFF_WORK_NAME, ExistingWorkPolicy.Replace, WorkNetwork.Any)

    /**
     * Runs [SyncBackgroundRun.handOff] once the device is on Wi-Fi: on another network, the server couldn't be reached,
     * as one at home can't be from outside, and by the time the person is back [handOff]'s own retries can be hours
     * apart. An app that only works while it is open hears of the network it moves to, so it needs none.
     */
    fun handOffOnWifi() {
        if (work.runsWhileClosed) enqueue(HAND_OFF_ON_WIFI_WORK_NAME, ExistingWorkPolicy.Replace, WIFI)
    }

    /**
     * Runs [SyncBackgroundRun.retry] as soon as there is a network, as work that runs again with a growing backoff
     * until a run gets through. Work for it already waiting or retrying carries on instead, keeping its backoff:
     * replacing it would start it over at once after each run that leaves work.
     */
    fun retry() = enqueue(RETRY_WORK_NAME, ExistingWorkPolicy.Keep, WorkNetwork.Any)

    /**
     * Runs [SyncBackgroundRun.longRun] as work that shows its progress in a notification and keeps going when the app
     * leaves the front, on any network when [onMetered], otherwise on Wi-Fi. Work for it already waiting or going
     * carries on instead, as a second would only wait for the same run.
     */
    fun longRun(onMetered: Boolean) =
        enqueue(LONG_RUN_WORK_NAME, ExistingWorkPolicy.Keep, if (onMetered) WorkNetwork.Any else WIFI)

    /**
     * Drops the long run's work, waiting or retrying, as the device leaves its account: left waiting, it would carry on
     * in place of the next account's long run, at its own retry's time.
     */
    fun dropLongRun() = work.cancel(LONG_RUN_WORK_NAME)

    /**
     * Runs [SyncBackgroundRun.sendLocalTitles] as work that shows its progress in a notification and keeps the app
     * running until the files of local titles are sent, on Wi-Fi. They are sent while the app runs anyway, so an app
     * that only works while it is open needs none. Work for it already waiting or going carries on instead.
     */
    fun sendLocalTitles() {
        if (work.runsWhileClosed) enqueue(LOCAL_TITLES_WORK_NAME, ExistingWorkPolicy.Keep, WIFI)
    }

    /** Ends the work of [sendLocalTitles], as the person paused syncing or stopped sending. */
    fun dropLocalTitles() = work.cancel(LOCAL_TITLES_WORK_NAME)

    private fun enqueue(name: String, policy: ExistingWorkPolicy, network: WorkNetwork) {
        work.enqueue(name, policy, BackgroundWorkRequest(kind = name, network = network, backoff = BACKOFF))
    }

    companion object {
        // Work queued under these names stays queued across app updates, so they never change
        const val PERIODIC_WORK_NAME = "SyncPeriodic"
        const val HAND_OFF_WORK_NAME = "SyncHandOff"
        const val HAND_OFF_ON_WIFI_WORK_NAME = "SyncHandOffOnWifi"
        const val RETRY_WORK_NAME = "SyncRetry"
        const val LONG_RUN_WORK_NAME = "SyncLongRun"
        const val LOCAL_TITLES_WORK_NAME = "SyncLocalTitles"

        /**
         * Wi-Fi the system calls metered, such as a phone's hotspot, counts, as it does for the run
         * ([app.katari.core.platform.network.NetworkState.countsAsWifi]).
         */
        private val WIFI = WorkNetwork(wifi = true)

        private val BACKOFF = WorkBackoff(initialDelay = 30.seconds)
    }
}
