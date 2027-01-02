package eu.kanade.tachiyomi.ui.stats.recap.delivery

import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.WorkOutcome
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.StringKey
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import tachiyomi.data.ActiveProfileProvider
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/**
 * The daily check that posts the monthly and yearly statistics recaps once they are due. A new schedule's first check
 * waits for the next 10:00 in the device's time zone, so a recap arrives in the morning.
 */
@Inject
class StatisticsRecapSchedule(
    private val work: BackgroundWork,
    private val activeProfileProvider: ActiveProfileProvider,
    private val recapDue: StatisticsRecapDue,
) {
    /** Matches the schedule to the active profile's settings. */
    suspend fun setupTask() {
        if (!recapDue.isAskedFor(activeProfileProvider.activeProfileId)) {
            work.cancel(WORK_NAME)
            return
        }
        work.schedulePeriodic(
            WORK_NAME,
            1.days,
            BackgroundWorkRequest(kind = WORK_NAME),
            firstRunIn = delayUntilFirstRun(),
        )
    }

    /** How long from now until a new schedule's first check. */
    private fun delayUntilFirstRun(): Duration {
        val now = Clock.System.now()
        val zone = TimeZoneContext.System.currentTimeZone()
        val today = now.toLocalDateTime(zone).date
        fun LocalDate.runAt() = atTime(RUN_TIME).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE)
        val runToday = today.runAt()
        val run = if (runToday > now) runToday else today.plus(1, DateTimeUnit.DAY).runAt()
        return run - now
    }

    companion object {
        // Work queued under this name stays queued across app updates, so it never changes
        const val WORK_NAME = "StatisticsRecapNotification"

        private val RUN_TIME = LocalTime(10, 0)
    }
}

/** Runs the [StatisticsRecapDue] check for the active profile. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(StatisticsRecapSchedule.WORK_NAME)
class StatisticsRecapTask(
    private val activeProfileProvider: ActiveProfileProvider,
    private val recapDue: StatisticsRecapDue,
) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome = recapDue.postDue(activeProfileProvider.activeProfileId)
}
