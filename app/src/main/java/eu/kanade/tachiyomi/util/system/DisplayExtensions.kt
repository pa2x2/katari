package eu.kanade.tachiyomi.util.system

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.view.View
import app.katari.core.common.device.isTv

/**
 * Returns true if current context is in night mode
 */
fun Context.isNightMode(): Boolean {
    return resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}

fun Activity.hasDisplayCutout(): Boolean {
    return window.decorView.hasDisplayCutout()
}

fun View.hasDisplayCutout(): Boolean {
    return rootWindowInsets?.displayCutout != null
}

fun Context.isNavigationBarNeedsScrim(): Boolean {
    return !isTv && InternalResourceHelper.getBoolean(this, "config_navBarNeedsScrim", true)
}
