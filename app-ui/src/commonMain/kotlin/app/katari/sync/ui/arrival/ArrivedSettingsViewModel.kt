package app.katari.sync.ui.arrival

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.metro.AppCoroutineScope
import app.katari.sync.client.arrival.ArrivedSetting
import app.katari.sync.client.arrival.SettingArrivals
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO

/**
 * The settings other devices changed here, for the Sync page's rows, the list they open and the sheet a message about
 * them opens. Keep mine can change this device's sync choices, so it runs in the app's scope, as choices made on What
 * syncs do, and so does marking changes seen: neither is cut short by a closing sheet or a profile switch.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class ArrivedSettingsViewModel(
    private val arrivals: SettingArrivals,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {
    /** Null until first read. */
    val changes: StateFlow<List<ArrivedSetting>?> =
        arrivals.changes().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun keepMine(settings: List<ArrivedSetting>, everywhere: Boolean) {
        appScope.launchIO { arrivals.keepMine(settings, everywhere) }
    }

    fun markSeen(changes: List<ArrivedSetting>) {
        if (changes.any { !it.seen }) appScope.launchIO { arrivals.markSeen(changes) }
    }
}
