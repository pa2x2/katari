package app.katari.android.lock

import android.app.Activity
import android.app.ActivityOptions
import android.app.Application
import android.content.Intent
import android.os.Bundle
import app.katari.profiles.lock.ActiveProfileLock
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.ui.security.BiometricAuthentication
import eu.kanade.tachiyomi.ui.security.UnlockActivity
import eu.kanade.tachiyomi.util.system.isAuthenticationSupported
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** An activity that decides itself whether the app lock may ask over it now. Over any other activity it always may. */
interface AppLockAware {
    val allowsAppUnlock: Boolean
}

/**
 * Puts every activity of the app behind the app lock, those of features and libraries included: whichever comes to the
 * front while the open profile is held locked ([ActiveProfileLock]) gets the unlock screen over it.
 */
@SingleIn(AppScope::class)
@Inject
class AppLockPrompt(
    private val lock: ActiveProfileLock,
    private val security: SecurityPreferences,
) : Application.ActivityLifecycleCallbacks {
    private var activityInFront: Activity? = null

    fun install(application: Application, scope: CoroutineScope) {
        application.registerActivityLifecycleCallbacks(this)
        // The lock can hold after an activity came to the front, as the time away is checked only then. And another
        // activity can come to the front while an unlock is asked elsewhere, which then ends without one.
        scope.launch(Dispatchers.Main) {
            combine(lock.isHeld, BiometricAuthentication.isAuthenticating) { held, asking -> held && !asking }
                .collect { if (it) ask() }
        }
    }

    /** Asks for the unlock over the activity in front when the lock is held and that activity allows it. */
    fun ask() {
        val activity = activityInFront?.takeUnless(Activity::isFinishing) ?: return
        if (!lock.isHeld.value || BiometricAuthentication.isAuthenticating.value) return
        if ((activity as? AppLockAware)?.allowsAppUnlock == false) return
        if (!security.useAuthenticator.get()) return
        if (!activity.isAuthenticationSupported()) {
            security.useAuthenticator.set(false)
            lock.release()
            return
        }

        activityInFront = null
        activity.startActivity(
            // Without the flag a playing video would go to picture-in-picture, as when the user leaves it
            Intent(activity, UnlockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            ActivityOptions.makeCustomAnimation(activity, 0, 0).toBundle(),
        )
    }

    override fun onActivityResumed(activity: Activity) {
        activityInFront = activity
        ask()
    }

    override fun onActivityPaused(activity: Activity) {
        if (activityInFront === activity) activityInFront = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
