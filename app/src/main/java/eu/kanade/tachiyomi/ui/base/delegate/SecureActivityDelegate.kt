package eu.kanade.tachiyomi.ui.base.delegate

import android.app.Activity
import android.content.Intent
import android.os.Build
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.katari.android.di.appGraph
import eu.kanade.tachiyomi.core.security.setSecureScreen
import eu.kanade.tachiyomi.ui.security.BiometricAuthentication
import eu.kanade.tachiyomi.ui.security.UnlockActivity
import eu.kanade.tachiyomi.util.system.isAuthenticationSupported
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

interface SecureActivityDelegate {
    /**
     * Puts [activity] behind the app lock. The lock's prompt waits while [appUnlockAllowed] is false, for an activity
     * that first decides itself what to unlock.
     */
    fun registerSecureActivity(activity: AppCompatActivity, appUnlockAllowed: () -> Boolean = { true })

    /** Asks for the app unlock when the app is locked and the registered activity allows it. */
    fun requestAppUnlock()
}

class SecureActivityDelegateImpl : SecureActivityDelegate, DefaultLifecycleObserver {

    private lateinit var activity: AppCompatActivity
    private lateinit var appUnlockAllowed: () -> Boolean

    private val preferences by lazy { activity.appGraph.basePreferences }
    private val securityPreferences by lazy { activity.appGraph.securityPreferences }

    override fun registerSecureActivity(activity: AppCompatActivity, appUnlockAllowed: () -> Boolean) {
        this.activity = activity
        this.appUnlockAllowed = appUnlockAllowed
        activity.lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        setSecureScreen()
        askWhenHeld()
    }

    override fun onResume(owner: LifecycleOwner) {
        requestAppUnlock()
    }

    override fun requestAppUnlock() {
        if (!securityPreferences.useAuthenticator.get()) return
        if (activity.isAuthenticationSupported()) {
            if (!activity.appGraph.activeProfileLock.isHeld.value) return
            if (BiometricAuthentication.isAuthenticating) return
            if (!appUnlockAllowed()) return
            activity.startActivity(Intent(activity, UnlockActivity::class.java))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
        } else {
            securityPreferences.useAuthenticator.set(false)
        }
    }

    // The lock can hold after the activity resumed: the app checks how long the user was away only once it is back in
    // front, after the activity's onResume asked
    private fun askWhenHeld() {
        activity.appGraph.activeProfileLock.isHeld
            .onEach { held ->
                if (held && activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) requestAppUnlock()
            }
            .launchIn(activity.lifecycleScope)
    }

    private fun setSecureScreen() {
        securityPreferences.screenKeptSecure(preferences.incognitoMode)
            .onEach(activity.window::setSecureScreen)
            .launchIn(activity.lifecycleScope)
    }
}
