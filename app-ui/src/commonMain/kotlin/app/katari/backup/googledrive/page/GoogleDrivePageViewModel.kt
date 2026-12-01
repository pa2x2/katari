package app.katari.backup.googledrive.page

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.backup.googledrive.account.GoogleDriveAccount
import app.katari.backup.googledrive.account.GoogleDriveState
import app.katari.core.metro.AppCoroutineScope
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Google Drive's rows on its backup page: the account to sign out of and the Katari folder to rename (D008, D013). */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class GoogleDrivePageViewModel(
    private val account: GoogleDriveAccount,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {
    /** Null until read. */
    val state: StateFlow<GoogleDriveState?> = account.state.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val renameFailureChannel = Channel<String>(Channel.BUFFERED)

    /** Why a rename failed, as Drive or the connection said it. */
    val renameFailures = renameFailureChannel.receiveAsFlow()

    /** In the app's scope, so leaving the page doesn't keep Google from dropping the sign-in. */
    fun signOut() {
        appScope.launch { account.signOut() }
    }

    fun rename(name: String) {
        viewModelScope.launch {
            try {
                account.rename(name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                renameFailureChannel.send(e.message.orEmpty())
            }
        }
    }
}
