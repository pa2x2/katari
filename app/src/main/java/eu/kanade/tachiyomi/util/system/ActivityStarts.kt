package eu.kanade.tachiyomi.util.system

import android.app.ActivityManager

/**
 * Whether Android lets the app start an activity now, which it allows only while one of the app's own activities is in
 * front and otherwise drops without an error. Asks the system, which knows the moment the app leaves, unlike the process
 * lifecycle, which reports it about a second late.
 */
fun canStartActivities(): Boolean {
    val state = ActivityManager.RunningAppProcessInfo()
    ActivityManager.getMyMemoryState(state)
    return state.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
}
