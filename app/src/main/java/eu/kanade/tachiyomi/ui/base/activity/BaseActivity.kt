package eu.kanade.tachiyomi.ui.base.activity

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import eu.kanade.tachiyomi.ui.base.delegate.ThemingDelegate
import eu.kanade.tachiyomi.ui.base.delegate.ThemingDelegateImpl
import eu.kanade.tachiyomi.ui.security.BiometricAuthenticationController
import eu.kanade.tachiyomi.ui.security.BiometricAuthenticationResult

open class BaseActivity :
    AppCompatActivity(),
    ThemingDelegate by ThemingDelegateImpl() {

    private val biometricAuthenticationController = BiometricAuthenticationController(
        activity = this,
        onUnclaimedResult = ::onUnclaimedAuthenticationResult,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        applyAppTheme(this)
        super.onCreate(savedInstanceState)
    }

    internal fun launchAuthentication(
        promptInfo: BiometricPrompt.PromptInfo,
        resultHandler: ((BiometricAuthenticationResult) -> Unit)? = null,
    ): Boolean = biometricAuthenticationController.launch(promptInfo, resultHandler)

    internal fun cancelAuthentication() = biometricAuthenticationController.cancel()

    internal open fun onUnclaimedAuthenticationResult(result: BiometricAuthenticationResult) = Unit
}
