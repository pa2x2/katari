package tachiyomi.domain.statistics.recap

import kotlinx.coroutines.flow.Flow

/** Activity for recaps; local dates are inclusive `yyyy-MM-dd` bounds. */
interface StatisticsRecapRepository {
    suspend fun getActivity(profileId: Long, startLocalDate: String, endLocalDate: String): StatisticsRecapActivity

    suspend fun getPeriodTotals(
        profileId: Long,
        startLocalDate: String,
        endLocalDate: String,
    ): StatisticsRecapPeriodTotals

    fun subscribeHasActivity(profileId: Long, startLocalDate: String, endLocalDate: String): Flow<Boolean>

    /** Months with timed activity and the time each holds, latest first. */
    fun subscribeActiveMonths(profileId: Long): Flow<List<StatisticsRecapMonth>>

    /**
     * The latest year recap edition, such as `2026-so-far` or `2026`, opened on any of the person's devices; null
     * before the first.
     */
    fun subscribeOpenedYearRecap(profileId: Long): Flow<String?>

    suspend fun getOpenedYearRecap(profileId: Long): String?

    suspend fun setOpenedYearRecap(profileId: Long, edition: String)
}
