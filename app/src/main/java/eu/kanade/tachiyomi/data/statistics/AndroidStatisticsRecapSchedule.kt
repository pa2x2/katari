package eu.kanade.tachiyomi.data.statistics

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import app.katari.profiles.core.ProfileStore
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.enqueueUniquePeriodicWorkFromCurrentClock
import eu.kanade.tachiyomi.util.system.workManager
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.statistics.service.StatisticsPreferences
import tachiyomi.domain.statistics.service.StatisticsRecapSchedule
import tachiyomi.domain.statistics.service.StatisticsRecapSchedule.Companion.WORK_NAME
import java.util.concurrent.TimeUnit
import kotlin.time.toJavaDuration

@Inject
class AndroidStatisticsRecapSchedule(
    private val application: Application,
    private val activeProfileProvider: ActiveProfileProvider,
    private val profileStore: ProfileStore,
) : StatisticsRecapSchedule {
    override suspend fun setupTask() {
        val profileId = activeProfileProvider.activeProfileId
        val preferences = StatisticsPreferences(profileStore.profileStore(profileId))
        if (!preferences.monthlyRecapNotification.get() && !preferences.yearlyRecapNotification.get()) {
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
