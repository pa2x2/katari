package eu.kanade.tachiyomi.ui.stats.recap.delivery

import app.katari.profiles.core.ProfileStore
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.stats.localToday
import eu.kanade.tachiyomi.ui.stats.recap.period.StatisticsRecapPeriod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.statistics.recap.StatisticsRecapRepository
import tachiyomi.domain.statistics.service.StatisticsPreferences

/**
 * The active profile's year recap that is new and not opened yet, while it has activity to show; null otherwise.
 * Drives the marks that point to it.
 */
@Inject
class StatisticsUnopenedYearRecap(
    private val activeProfileProvider: ActiveProfileProvider,
    private val profileStore: ProfileStore,
    private val recapRepository: StatisticsRecapRepository,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun subscribe(): Flow<StatisticsRecapPeriod.Year?> = combine(
        localToday().map(::newYearRecap).distinctUntilChanged(),
        activeProfileProvider.activeProfileIdFlow,
        ::Pair,
    ).flatMapLatest { (recap, profileId) ->
        if (recap == null) return@flatMapLatest flowOf(null)
        combine(
            StatisticsPreferences(profileStore.profileStore(profileId)).lastOpenedYearRecap.changes(),
            recapRepository.subscribeHasActivity(profileId, recap.start.toString(), recap.end.toString()),
        ) { lastOpened, hasActivity -> recap.takeIf { hasActivity && lastOpened != it.editionKey } }
    }
}
