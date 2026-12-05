package app.katari.android.launch

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import eu.kanade.tachiyomi.util.system.toast
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

/*
 * Starting a screen of the system or another app, which a device can lack: Android TV and some ROMs have no
 * "Install unknown apps" or notification settings page. A missing or refused screen shows a toast instead of crashing.
 */

fun Context.startActivityOrToast(intent: Intent) {
    toastIfNoActivity { startActivity(intent) }
}

fun <I> ActivityResultLauncher<I>.launchOrToast(context: Context, input: I) {
    context.toastIfNoActivity { launch(input) }
}

private inline fun Context.toastIfNoActivity(start: () -> Unit) {
    try {
        start()
    } catch (e: ActivityNotFoundException) {
        logcat(LogPriority.WARN, e)
        toast(stringResource(MR.strings.no_app_found))
    } catch (e: SecurityException) {
        logcat(LogPriority.WARN, e)
        toast(stringResource(MR.strings.no_app_found))
    }
}
