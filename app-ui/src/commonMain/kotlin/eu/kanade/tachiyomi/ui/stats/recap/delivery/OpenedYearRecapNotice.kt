package eu.kanade.tachiyomi.ui.stats.recap.delivery

import app.katari.core.metro.AppCoroutineScope
import app.katari.profiles.core.ProfileStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.statistics.recap.StatisticsRecapRepository
import tachiyomi.domain.statistics.service.StatisticsPreferences

/**
 * Withdraws the year recap's notification once the recap it told of is opened, on this device or on another one sync
 * heard from, so a recap watched anywhere isn't still waiting to be opened here.
 */
@Inject
@SingleIn(AppScope::class)
class OpenedYearRecapNotice(
    private val activeProfileProvider: ActiveProfileProvider,
    private val profileStore: ProfileStore,
    private val recapRepository: StatisticsRecapRepository,
    private val notifications: StatisticsRecapNotifications,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun start() {
        scope.launch {
            activeProfileProvider.activeProfileIdFlow
                .flatMapLatest { profileId ->
                    combine(
                        StatisticsPreferences(profileStore.profileStore(profileId)).lastYearRecapNotification.changes(),
                        recapRepository.subscribeOpenedYearRecap(profileId),
                    ) { told, opened -> told.isNotEmpty() && told == opened }
                }
                .distinctUntilChanged()
                .filter { it }
                .collect { notifications.withdrawYear() }
        }
    }
}
