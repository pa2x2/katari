package app.katari.core.common.device

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

val Context.isTv: Boolean get() = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

/**
 * Whether this is a TV with no app for [intent]. Most TVs answer for what they leave out, such as the file and folder
 * pickers, with a stub that only says no app can do this, so asking whether anything opens isn't enough.
 */
fun Context.isTvWithoutAppFor(intent: Intent): Boolean {
    if (!isTv) return false
    val app = intent.resolveActivity(packageManager)
    return app == null || app.packageName == TV_STUBS_PACKAGE
}

private const val TV_STUBS_PACKAGE = "com.android.tv.frameworkpackagestubs"
