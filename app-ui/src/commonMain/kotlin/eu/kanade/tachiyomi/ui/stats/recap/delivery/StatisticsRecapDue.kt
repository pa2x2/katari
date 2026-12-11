package eu.kanade.tachiyomi.ui.stats.recap.delivery

import app.katari.profiles.core.ProfileStore
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.stats.recap.period.StatisticsRecapPeriod
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.statistics.recap.StatisticsRecapRepository
import tachiyomi.domain.statistics.service.StatisticsPreferences
import tachiyomi.domain.work.WorkOutcome
import java.time.LocalDate
import java.time.YearMonth

/**
 * The recaps of a profile that are due to be told about, each once: the previous month's once it is over, and the
 * year's on December 1 (so far) and January 1 (whole year), when the profile asks for them and it wasn't opened
 * already, perhaps on another device.
 *
 * Checked daily rather than on those dates, so a device that is off or idle that day still gets the recap later.
 */
@Inject
class StatisticsRecapDue(
    private val profileStore: ProfileStore,
    private val repository: StatisticsRecapRepository,
    private val notifications: StatisticsRecapNotifications,
) {
    /** Whether [profileId] asks for any recap, which is when the platform's daily check runs. */
    fun isAskedFor(profileId: Long): Boolean {
        val preferences = StatisticsPreferences(profileStore.profileStore(profileId))
        return preferences.monthlyRecapNotification.get() || preferences.yearlyRecapNotification.get()
    }

    /**
     * The daily check: posts each recap of [profileId] that is due, then records it as told; a failed check runs again
     * later. A period with nothing timed, or a year recap already opened, is recorded without a post.
     */
    suspend fun postDue(profileId: Long): WorkOutcome = try {
        val preferences = StatisticsPreferences(profileStore.profileStore(profileId))
        deliverMonth(profileId, preferences, notifications::post)
        deliverYear(profileId, preferences, notifications::post)
        WorkOutcome.Done
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Checking for due statistics recaps failed" }
        WorkOutcome.RetryLater
    }

    private suspend fun deliverMonth(
        profileId: Long,
        preferences: StatisticsPreferences,
        tell: (DueStatisticsRecap) -> Unit,
    ) {
        if (!preferences.monthlyRecapNotification.get()) return
        val month = YearMonth.now().minusMonths(1L)
        if (preferences.lastRecapNotificationMonth.get() >= month.toString()) return
        val period = StatisticsRecapPeriod.Month(month)
        headlineOf(profileId, period)?.let { tell(DueStatisticsRecap.Month(profileId, period, it)) }
        preferences.lastRecapNotificationMonth.set(month.toString())
    }

    private suspend fun deliverYear(
        profileId: Long,
        preferences: StatisticsPreferences,
        tell: (DueStatisticsRecap) -> Unit,
    ) {
        if (!preferences.yearlyRecapNotification.get()) return
        val period = newYearRecap(LocalDate.now()) ?: return
        if (preferences.lastYearRecapNotification.get() == period.editionKey) return
        if (repository.getOpenedYearRecap(profileId) != period.editionKey) {
            headlineOf(profileId, period)?.let { tell(DueStatisticsRecap.Year(profileId, period, it)) }
        }
        preferences.lastYearRecapNotification.set(period.editionKey)
    }

    private suspend fun headlineOf(profileId: Long, period: StatisticsRecapPeriod): StatisticsRecapHeadline? {
        val activity = repository.getActivity(profileId, period.start.toString(), period.end.toString())
        return recapHeadline(period, activity)
    }
}

/** A recap of [profileId] to tell about. */
sealed interface DueStatisticsRecap {
    val profileId: Long
    val period: StatisticsRecapPeriod
    val headline: StatisticsRecapHeadline

    data class Month(
        override val profileId: Long,
        override val period: StatisticsRecapPeriod.Month,
        override val headline: StatisticsRecapHeadline,
    ) : DueStatisticsRecap

    data class Year(
        override val profileId: Long,
        override val period: StatisticsRecapPeriod.Year,
        override val headline: StatisticsRecapHeadline,
    ) : DueStatisticsRecap
}
