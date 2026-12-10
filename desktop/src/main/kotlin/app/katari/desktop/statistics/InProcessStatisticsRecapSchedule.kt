package app.katari.desktop.statistics

import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.ui.stats.recap.delivery.StatisticsRecapDue
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.statistics.service.StatisticsRecapSchedule
import tachiyomi.domain.statistics.service.StatisticsRecapSchedule.Companion.WORK_NAME
import kotlin.time.Duration.Companion.days

/**
 * The daily check for the active profile's due recaps as a periodic [InProcessWork] schedule, which runs while the app
 * is open and once at launch when the app was closed while it was due (D019). It is set up while the profile asks for a
 * recap, as Android's daily job is.
 */
@Inject
@SingleIn(AppScope::class)
class InProcessStatisticsRecapSchedule(
    private val work: InProcessWork,
    private val activeProfileProvider: ActiveProfileProvider,
    private val recapDue: StatisticsRecapDue,
) : StatisticsRecapSchedule, ResumableWork {
    override val kinds: Set<String> = setOf(WORK_NAME)

    override suspend fun setupTask() {
        if (!recapDue.isAskedFor(activeProfileProvider.activeProfileId)) {
            work.cancelPeriodic(WORK_NAME)
            return
        }
        work.schedulePeriodic(
            WORK_NAME,
            1.days,
            InProcessWorkRequest(resumeAs = WORK_NAME) { recapDue.postDue(activeProfileProvider.activeProfileId) },
            firstRunIn = StatisticsRecapSchedule.delayUntilFirstRun(),
        )
    }

    override suspend fun resume(kind: String, input: Map<String, String>) {
        setupTask()
    }
}
