package app.katari.backup.googledrive.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.backup.googledrive.account.GoogleDriveAccount
import app.katari.codesignin.CodeSignInFailure
import app.katari.codesignin.SignInCode
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Setting Google Drive up (D011, D007): the folder's name, then a code the person enters on Google's page while this
 * waits, asking Google again at once whenever the person comes back to the app.
 */
@Inject
@ViewModelKey
@ContributesIntoMap(AppUiScope::class)
class GoogleDriveSetupViewModel(private val account: GoogleDriveAccount) : ViewModel() {
    val signIn: StateFlow<SignInState>
        field = MutableStateFlow<SignInState>(SignInState.Idle)

    /** What the device folder is called, for the path the screen shows; empty until known. */
    val deviceFolderName: StateFlow<String>
        field = MutableStateFlow("")

    /** The Katari folder's name the person gave last, to start the field with. */
    val folderName: String get() = account.folderName

    val canSignIn: Boolean get() = account.canSignIn

    private val checkNow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var signingIn: Job? = null

    init {
        viewModelScope.launch { deviceFolderName.value = account.deviceFolderName() }
    }

    fun start(folderName: String) {
        signingIn?.cancel()
        signingIn = viewModelScope.launch {
            signIn.value = SignInState.Requesting
            signIn.value = try {
                val code = account.requestCode()
                signIn.value = SignInState.Code(code)
                account.signIn(code, folderName, checkNow)
                SignInState.Done
            } catch (e: CancellationException) {
                throw e
            } catch (e: CodeSignInFailure.Declined) {
                SignInState.Failed(SignInProblem.NotCompleted)
            } catch (e: CodeSignInFailure.Expired) {
                SignInState.Failed(SignInProblem.NotCompleted)
            } catch (e: Exception) {
                SignInState.Failed(SignInProblem.Other(e.message.orEmpty()))
            }
        }
    }

    fun cancel() {
        signingIn?.cancel()
        signIn.value = SignInState.Idle
    }

    /** Asks Google at once whether the person allowed the code, such as when they come back from its page. */
    fun checkNow() {
        checkNow.tryEmit(Unit)
    }

    sealed interface SignInState {
        data object Idle : SignInState
        data object Requesting : SignInState
        data class Code(val code: SignInCode) : SignInState
        data object Done : SignInState
        data class Failed(val problem: SignInProblem) : SignInState
    }

    sealed interface SignInProblem {
        /** Access wasn't allowed on Google's page, or the code ran out first. */
        data object NotCompleted : SignInProblem
        data class Other(val message: String) : SignInProblem
    }
}
