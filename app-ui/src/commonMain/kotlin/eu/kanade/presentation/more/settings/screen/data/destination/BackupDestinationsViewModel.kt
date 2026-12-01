package eu.kanade.presentation.more.settings.screen.data.destination

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.data.backup.destination.BackupDeliveries
import eu.kanade.tachiyomi.data.backup.destination.BackupDestination
import eu.kanade.tachiyomi.data.backup.destination.BackupDestinations
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.minusAssign
import tachiyomi.core.common.preference.plusAssign
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.backup.service.BackupPreferences
import kotlin.time.Duration.Companion.seconds

/** Every backup destination with its settings and how its backups went, for the backup settings. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class BackupDestinationsViewModel(
    destinations: BackupDestinations,
    private val preferences: BackupPreferences,
    private val schedule: BackupCreateSchedule,
    private val deliveries: BackupDeliveries,
) : ViewModel() {
    val states: StateFlow<List<BackupDestinationState>> = combine(destinations.all.map(::stateOf)) { it.toList() }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5.seconds),
            destinations.all.map(::BackupDestinationState),
        )

    fun setAutomatic(destinationId: String, automatic: Boolean) {
        if (automatic) {
            preferences.automaticDestinations += destinationId
        } else {
            preferences.automaticDestinations -= destinationId
        }
    }

    /** A backup with what automatic backups hold, which goes to [destinationId] now. */
    fun backUpNow(destinationId: String) {
        viewModelScope.launch { deliveries.backUpNow(destinationId) }
    }

    /** A backup the person started still runs, which a new one would not start beside. */
    suspend fun isManualBackupRunning(): Boolean = schedule.isManualBackupRunning()

    private fun stateOf(destination: BackupDestination): Flow<BackupDestinationState> {
        val id = destination.id
        val status = combine(
            preferences.lastBackupAt(id).changes(),
            preferences.kept(id).changes(),
            preferences.lastFailure(id).changes(),
            preferences.waitingSince(id).changes(),
        ) { lastBackupAt, kept, lastFailure, waitingSince ->
            BackupDestinationState(
                destination = destination,
                lastBackupAt = lastBackupAt,
                kept = kept,
                lastFailure = lastFailure,
                waitingSince = waitingSince,
            )
        }
        return combine(
            status,
            destination.place(),
            preferences.automaticDestinations.changes(),
            preferences.keep(id).changes(),
            deliveries.underWay,
        ) { state, place, automatic, keep, underWay ->
            state.copy(place = place, isAutomatic = id in automatic, keep = keep, isBackingUp = id in underWay)
        }
    }
}
