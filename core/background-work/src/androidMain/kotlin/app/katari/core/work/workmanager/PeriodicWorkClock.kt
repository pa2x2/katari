package app.katari.core.work.workmanager

import androidx.work.WorkInfo
import androidx.work.WorkRequest

/**
 * Whether this periodic work waits longer than any schedule WorkManager makes on a steady clock: its initial delay plus
 * a whole period, or plus the longest backoff after a retry.
 *
 * WorkManager counts each period from the start of the previous run. Once the clock is set back past that start, the
 * next run lies more than a period ahead and stays there until the clock catches up, which can take months.
 */
internal fun WorkInfo.isScheduledBeyondItsPeriod(nowMillis: Long): Boolean {
    val period = periodicityInfo?.repeatIntervalMillis ?: return false
    if (state != WorkInfo.State.ENQUEUED || nextScheduleTimeMillis == Long.MAX_VALUE) return false
    return nextScheduleTimeMillis - nowMillis > initialDelayMillis + maxOf(period, WorkRequest.MAX_BACKOFF_MILLIS)
}
