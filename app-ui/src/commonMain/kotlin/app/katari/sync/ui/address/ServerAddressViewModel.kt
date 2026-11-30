package app.katari.sync.ui.address

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.sync.client.account.ServerCheck
import app.katari.sync.client.account.ServerMove
import app.katari.sync.client.account.SyncAccount
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.util.lang.launchIO

/**
 * Following this device's server to a new address: the address is checked as it is typed, as at sign-in, and
 * the server found there is told apart from the one the device syncs with before it moves.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class ServerAddressViewModel(private val account: SyncAccount) : ViewModel() {
    private val typedAddress = TypedAddressCheck(viewModelScope, account::checkServer)

    val check: StateFlow<AddressCheck> = typedAddress.state

    /** Whether the server a check found ready is the one this device syncs with; null until one is found. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val isThisServer: StateFlow<Boolean?> = check
        .mapLatest { shown ->
            ((shown as? AddressCheck.Checked)?.check as? ServerCheck.Ready)?.let { account.isThisServer(it) }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val move: StateFlow<MoveState>
        field = MutableStateFlow<MoveState>(MoveState.Idle)

    /**
     * Each move that went through, heard only by a dialog open at that moment: the model outlives the dialog, so a
     * state saying so would close the next one as soon as it opened.
     */
    val moved: SharedFlow<Unit>
        field = MutableSharedFlow<Unit>()

    /** Checks [address] once typing has paused; an empty one is not checked. */
    fun addressChanged(address: String) {
        if (move.value is MoveState.Failed) move.value = MoveState.Idle
        typedAddress.changed(address)
    }

    fun moveTo(address: String) {
        if (move.value == MoveState.Moving) return
        move.value = MoveState.Moving
        viewModelScope.launchIO {
            when (val result = account.moveServer(address)) {
                ServerMove.Moved -> {
                    move.value = MoveState.Idle
                    moved.emit(Unit)
                }
                else -> move.value = MoveState.Failed(result)
            }
        }
    }

    sealed interface MoveState {
        data object Idle : MoveState

        data object Moving : MoveState

        data class Failed(val result: ServerMove) : MoveState
    }
}
