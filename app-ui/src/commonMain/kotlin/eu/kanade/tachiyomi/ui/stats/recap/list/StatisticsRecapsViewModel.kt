package eu.kanade.tachiyomi.ui.stats.recap.list

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.ui.stats.localToday
import eu.kanade.tachiyomi.ui.stats.recap.delivery.StatisticsUnopenedYearRecap
import eu.kanade.tachiyomi.ui.stats.recap.delivery.listedRecapYears
import eu.kanade.tachiyomi.ui.stats.recap.period.StatisticsRecapPeriod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.statistics.recap.StatisticsRecapRepository
import java.time.YearMonth

/** Every recap the active profile can watch: years with activity, and each finished month with activity. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class StatisticsRecapsViewModel(
    activeProfileProvider: ActiveProfileProvider,
    recapRepository: StatisticsRecapRepository,
    unopenedYearRecap: StatisticsUnopenedYearRecap,
) : ViewModel() {

    val state: StateFlow<StatisticsRecapsViewModel.State?>
        field = MutableStateFlow<StatisticsRecapsViewModel.State?>(null)

    init {
        viewModelScope.launchIO {
            @OptIn(ExperimentalCoroutinesApi::class)
            activeProfileProvider.activeProfileIdFlow
                .flatMapLatest { profileId ->
                    combine(
                        recapRepository.subscribeActiveMonths(profileId),
                        unopenedYearRecap.subscribe(),
                        localToday(),
                    ) { activeMonths, unopened, today ->
                        val currentMonth = YearMonth.from(today)
                        val months = activeMonths.map {
                            RecapMonth(StatisticsRecapPeriod.Month(YearMonth.parse(it.month)), it.durationMillis)
                        }
                        State(
                            years = listedRecapYears(months.mapTo(HashSet()) { it.period.month.year }, today),
                            monthsByYear = months
                                .filter { it.period.month < currentMonth }
                                .groupBy { it.period.month.year }
                                .map { (year, yearMonths) -> RecapMonthsOfYear(year, yearMonths) },
                            unopened = unopened,
                        )
                    }
                }
                .collectLatest { newState -> state.value = newState }
        }
    }

    /** [monthsByYear] holds finished months, latest first; [unopened] is the year recap still marked as new. */
    @Immutable
    data class State(
        val years: List<StatisticsRecapPeriod.Year>,
        val monthsByYear: List<RecapMonthsOfYear>,
        val unopened: StatisticsRecapPeriod.Year?,
    )

    @Immutable
    data class RecapMonthsOfYear(val year: Int, val months: List<RecapMonth>)

    @Immutable
    data class RecapMonth(val period: StatisticsRecapPeriod.Month, val durationMillis: Long)
}
