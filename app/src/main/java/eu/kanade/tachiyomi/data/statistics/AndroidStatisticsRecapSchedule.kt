package eu.kanade.tachiyomi.data.statistics

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.stats.recap.delivery.StatisticsRecapDue
import eu.kanade.tachiyomi.util.system.enqueueUniquePeriodicWorkFromCurrentClock
import eu.kanade.tachiyomi.util.system.workManager
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.statistics.service.StatisticsRecapSchedule
import tachiyomi.domain.statistics.service.StatisticsRecapSchedule.Companion.WORK_NAME
import java.util.concurrent.TimeUnit
import kotlin.time.toJavaDuration

@Inject
class AndroidStatisticsRecapSchedule(
    private val application: Application,
    private val activeProfileProvider: ActiveProfileProvider,
    private val recapDue: StatisticsRecapDue,
) : StatisticsRecapSchedule {
    override suspend fun setupTask() {
        if (!recapDue.isAskedFor(activeProfileProvider.activeProfileId)) {
            application.workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<StatisticsRecapNotificationJob>(1L, TimeUnit.DAYS)
            .setInitialDelay(StatisticsRecapSchedule.delayUntilFirstRun().toJavaDuration())
            .addTag(WORK_NAME)
            .build()
        application.workManager.enqueueUniquePeriodicWorkFromCurrentClock(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
