package tachiyomi.domain.statistics.service

import app.katari.core.common.platform.PlatformFacility
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration

/**
 * The daily check that posts the monthly and yearly statistics recaps once they are due. A new schedule's first check
 * waits for the next 10:00 in the device's time zone, so a recap arrives in the morning.
 */
@PlatformFacility
interface StatisticsRecapSchedule {
    /** Matches the schedule to the active profile's settings. */
    suspend fun setupTask()

    companion object {
        // Work queued under this name stays queued across app updates, so it never changes
        const val WORK_NAME = "StatisticsRecapNotification"

        private val RUN_TIME = LocalTime(10, 0)

        /** How long from now until a new schedule's first check. */
        fun delayUntilFirstRun(): Duration {
            val now = Clock.System.now()
            val zone = TimeZoneContext.System.currentTimeZone()
            val today = now.toLocalDateTime(zone).date
            fun LocalDate.runAt() = atTime(RUN_TIME).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE)
            val runToday = today.runAt()
            val run = if (runToday > now) runToday else today.plus(1, DateTimeUnit.DAY).runAt()
            return run - now
        }
    }
}
