package app.katari.sync.ui.serveruse

import androidx.lifecycle.ViewModel
import app.katari.core.metro.AppCoroutineScope
import app.katari.sync.client.account.AccountCall
import app.katari.sync.client.account.SyncAccount
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.core.common.util.lang.launchIO

/** How changing whether this device syncs with its server, or only keeps backups there (D017), ended. */
sealed interface ServerUseChange {
    /** It syncs from now; [choicesWaiting] when the first-sync choices wait for the person. */
    data class Syncing(val choicesWaiting: Boolean) : ServerUseChange

    data object BackupsOnly : ServerUseChange

    /** The server couldn't be reached, or refused. */
    data object Failed : ServerUseChange
}

/**
 * Whether this device syncs with its server or only keeps backups there (D017), for the choice after signing in and
 * the Sync page's switch. A change runs in the app's scope: the server and the device change together, so leaving
 * the screen never stops one halfway.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class ServerUseViewModel(
    private val account: SyncAccount,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {
    val changing: StateFlow<Boolean>
        field = MutableStateFlow(false)

    /** How the last change ended, until the screen acted on it ([acted]). */
    val changed: StateFlow<ServerUseChange?>
        field = MutableStateFlow<ServerUseChange?>(null)

    fun setSyncing(syncs: Boolean) {
        if (changing.value) return
        changing.value = true
        appScope.launchIO {
            val call = if (syncs) account.startSyncing() else account.stopSyncing()
            changed.value = when {
                call !is AccountCall.Done -> ServerUseChange.Failed
                syncs -> ServerUseChange.Syncing(choicesWaiting = call.value == true)
                else -> ServerUseChange.BackupsOnly
            }
            changing.value = false
        }
    }

    fun acted() {
        changed.value = null
    }
}
