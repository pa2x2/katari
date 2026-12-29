package app.katari.android.tv

import android.app.Activity
import android.app.Application
import android.os.Bundle
import app.katari.presentation.kit.window.addTvScreenMargins

/** Gives every activity [addTvScreenMargins], on a TV. */
internal object TvScreenMargins : Application.ActivityLifecycleCallbacks {
    // After onCreate, as setting the content puts another view in place of the one there before
    override fun onActivityPostCreated(activity: Activity, savedInstanceState: Bundle?) {
        activity.window.addTvScreenMargins()
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
