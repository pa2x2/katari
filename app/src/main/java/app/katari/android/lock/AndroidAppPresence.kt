package app.katari.android.lock

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import app.katari.ui.host.AppPresence
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.ui.security.BiometricAuthentication
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * The person has left the app once none of its activities is in view. A video in picture-in-picture doesn't count as
 * being in the app, as it plays on over other apps; the process lifecycle would count it, because its activity stays
 * started. The device's own unlock screen, which the lock's prompt can open, sends the app to the background too; that
 * isn't leaving it.
 */
@SingleIn(AppScope::class)
@Inject
class AndroidAppPresence : AppPresence, Application.ActivityLifecycleCallbacks {
    private val started = mutableSetOf<Activity>()
    private val inView = MutableStateFlow(false)

    // Android reports a stop only once the way out has finished animating, so the time away counts from the pause
    @Volatile
    private var leftAt = TimeSource.Monotonic.markNow()

    override val isAway: Flow<Boolean> = inView
        .transformLatest { shown ->
            if (!shown) delay(SCREEN_CHANGE - leftAt.elapsedNow())
            emit(!shown && !BiometricAuthentication.isAuthenticating.value)
        }
        .distinctUntilChanged()

    /** Ends what is in picture-in-picture, which would otherwise stay over another profile and could be enlarged there. */
    fun closePictureInPicture() {
        started.filter(Activity::isInPictureInPictureMode).forEach(Activity::finish)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        // The mode changes while the activity stays started, so its start and stop don't tell
        (activity as? ComponentActivity)?.addOnPictureInPictureModeChangedListener {
            leftAt = TimeSource.Monotonic.markNow()
            update()
        }
    }

    override fun onActivityStarted(activity: Activity) {
        started += activity
        update()
    }

    override fun onActivityPaused(activity: Activity) {
        leftAt = TimeSource.Monotonic.markNow()
    }

    override fun onActivityStopped(activity: Activity) {
        started -= activity
        update()
    }

    private fun update() {
        inView.value = started.any { !it.isInPictureInPictureMode }
    }

    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    private companion object {
        /** Between two screens of the app, and while one is recreated, none is started for a moment. */
        val SCREEN_CHANGE = 700.milliseconds
    }
}
