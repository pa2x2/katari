package app.katari.sync.client.trigger

import app.katari.core.common.platform.PlatformFacility
import tachiyomi.domain.work.WorkBackoff
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * How the platform runs sync when no screen asks for it (D021, D022): Android's WorkManager, which also runs while
 * the app is closed, and on desktop the app's in-process work while it is open. Each platform's work calls
 * [SyncBackgroundRun], which holds what a run in the background does.
 */
@PlatformFacility
interface SyncBackgroundWork {
    /**
     * Keeps the app running while [connected], so the live channel stays open with the app closed, or lets it stop.
     * The platform tells [SyncTriggers.connectedInBackground] while it does. Only where an app closed by the person
     * stops running: a desktop app keeps running in the tray.
     */
    fun keepConnected(connected: Boolean)

    /** Runs [SyncBackgroundRun.periodic] about [every] while [enabled], or stops doing so. */
    suspend fun schedulePeriodic(enabled: Boolean, every: Duration)

    /**
     * Runs [SyncBackgroundRun.handOff] as soon as there is a network, as work the platform lets finish when the app
     * leaves the foreground and runs again until it succeeds: what was read or watched just now goes to the account
     * even when the app is closed right after. It replaces an earlier hand-off that hasn't finished, as it sends
     * everything that one would have.
     */
    fun handOff()

    /**
     * Runs [SyncBackgroundRun.handOff] once the device is on Wi-Fi: on another network, the server couldn't be reached,
     * as one at home can't be from outside, and by the time the person is back [handOff]'s own retries can be hours
     * apart. Only where a closed app stops running; replaces work for it already waiting.
     */
    fun handOffOnWifi()

    /**
     * Runs [SyncBackgroundRun.retry] as soon as there is a network, as work that runs again with a growing backoff
     * until a run gets through. Work for it already waiting or retrying carries on instead, keeping its backoff:
     * replacing it would start it over at once after each run that leaves work.
     */
    fun retry()

    /**
     * Runs [SyncBackgroundRun.longRun] as work that shows its progress in a notification and keeps going when the app
     * leaves the front, on any network when [onMetered], otherwise on an unmetered one. Work for it already waiting or
     * going carries on instead, as a second would only wait for the same run.
     */
    fun longRun(onMetered: Boolean)

    /**
     * Drops the long run's work, waiting or retrying, as the device leaves its account: left waiting, it would carry on
     * in place of the next account's long run, at its own retry's time.
     */
    fun dropLongRun()

    /**
     * Runs [SyncBackgroundRun.sendLocalTitles] as work that shows its progress in a notification and keeps the app
     * running until the files of local titles are sent, on an unmetered network. Only where a closed app stops running;
     * work for it already waiting or going carries on instead.
     */
    fun sendLocalTitles()

    /** Ends the work of [sendLocalTitles], as the person paused syncing or stopped sending. */
    fun dropLocalTitles()

    /** False while battery saver or a background restriction is on, which pauses background sync (D022). */
    fun allowsBackgroundSync(): Boolean

    companion object {
        // Work queued under these names stays queued across app updates, so they never change
        const val PERIODIC_WORK_NAME = "SyncPeriodic"
        const val HAND_OFF_WORK_NAME = "SyncHandOff"
        const val HAND_OFF_ON_WIFI_WORK_NAME = "SyncHandOffOnWifi"
        const val RETRY_WORK_NAME = "SyncRetry"
        const val LONG_RUN_WORK_NAME = "SyncLongRun"
        const val LOCAL_TITLES_WORK_NAME = "SyncLocalTitles"

        /** How long the hand-off, the retry and the long run wait before they run again after failing. */
        val BACKOFF = WorkBackoff(initialDelay = 30.seconds)
    }
}
