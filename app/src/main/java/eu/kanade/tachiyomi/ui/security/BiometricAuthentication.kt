package eu.kanade.tachiyomi.ui.security

import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.util.system.isAuthenticationSupported
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

object BiometricAuthentication {

    /**
     * Avoids a second app-lock request while the system authentication UI temporarily backgrounds
     * Katari on Android versions that host device credential authentication in another activity.
     */
    val isAuthenticating: StateFlow<Boolean>
        field = MutableStateFlow(false)

    internal fun authenticating(active: Boolean) {
        isAuthenticating.value = active
    }

    internal fun promptInfo(
        title: String,
        subtitle: String? = null,
        confirmationRequired: Boolean = true,
    ): BiometricPrompt.PromptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setConfirmationRequired(confirmationRequired)
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
        .build()

    suspend fun FragmentActivity.authenticate(
        title: String,
        subtitle: String? = stringResource(MR.strings.confirm_lock_change),
    ): Boolean {
        if (!isAuthenticationSupported()) return true

        val authenticationActivity = this as? BaseActivity ?: return false
        val answer = CompletableDeferred<BiometricAuthenticationResult>()
        val launched = authenticationActivity.launchAuthentication(promptInfo(title, subtitle)) { answer.complete(it) }
        if (!launched) return false

        val result = try {
            answer.await()
        } catch (e: CancellationException) {
            // Until a closed prompt has reported, the activity can't show the one that replaces it
            withContext(NonCancellable) {
                authenticationActivity.cancelAuthentication()
                answer.await()
            }
            throw e
        }
        return when (result) {
            BiometricAuthenticationResult.Success -> true
            is BiometricAuthenticationResult.Error -> {
                toast(result.message.toString())
                false
            }
            BiometricAuthenticationResult.Abandoned -> false
        }
    }
}
