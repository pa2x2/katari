package eu.kanade.tachiyomi.ui.security

import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import app.katari.android.di.appGraph
import app.katari.android.lock.AppLockAware
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

/**
 * Blank activity with a BiometricPrompt.
 */
class UnlockActivity : BaseActivity(), AppLockAware {
    override val allowsAppUnlock get() = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lock = appGraph.activeProfileLock
        // Android can queue a second unlock screen behind the first and create it only once the first has unlocked
        if (!lock.isHeld.value) {
            finish()
            return
        }
        lifecycleScope.launch {
            lock.isHeld.first { held -> !held }
            finish()
        }
        if (BiometricAuthentication.isAuthenticating.value) return

        // The prompt unlocks only the active profile, so name it once there is more than one to tell apart.
        val profileManager = appGraph.profileManager
        val lockedName = profileManager.activeProfile.value?.name
            ?.takeIf { profileManager.visibleProfiles.value.size > 1 }
            ?: stringResource(MR.strings.app_name)
        val _ = launchAuthentication(
            BiometricAuthentication.promptInfo(
                title = stringResource(MR.strings.unlock_app_title, lockedName),
                confirmationRequired = false,
            ),
        )
    }

    override fun onUnclaimedAuthenticationResult(result: BiometricAuthenticationResult) {
        when (result) {
            BiometricAuthenticationResult.Success ->
                appGraph.activeProfileLock.unlocked(appGraph.profileManager.activeProfileId)
            is BiometricAuthenticationResult.Error -> {
                logcat(LogPriority.ERROR) { result.message.toString() }
                finishAffinity()
            }
            BiometricAuthenticationResult.Abandoned -> Unit
        }
    }
}
