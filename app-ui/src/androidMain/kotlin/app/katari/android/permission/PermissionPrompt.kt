package app.katari.android.permission

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import app.katari.android.launch.launchOrToast

/** Whether a permission is granted, and the ways to ask for it. */
interface PermissionPrompt {
    val granted: Boolean

    /** Has Android ask for the permission, which it no longer does once it was refused twice. */
    fun ask()

    /** [ask] for a button, which opens the settings where the permission can still be given if Android won't ask. */
    fun askOrOpenSettings()
}

/** @param settings opens the page of Android's settings that has the permission. */
@Composable
fun rememberPermissionPrompt(permission: String, settings: () -> Intent): PermissionPrompt {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var isGranted by remember(permission) { mutableStateOf(context.has(permission)) }
    var buttonAsk by remember(permission) { mutableStateOf<ButtonAsk?>(null) }

    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isGranted = context.has(permission)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        isGranted = granted
        val ask = buttonAsk
        buttonAsk = null
        if (!granted && ask != null && !ask.wasAnswered(activity?.explains(permission) == true)) {
            settingsLauncher.launchOrToast(context, settings())
        }
    }
    return remember(permission, launcher) {
        object : PermissionPrompt {
            override val granted: Boolean get() = isGranted

            override fun ask() = launcher.launch(permission)

            override fun askOrOpenSettings() {
                buttonAsk = ButtonAsk(
                    explained = activity?.explains(permission) == true,
                    at = SystemClock.elapsedRealtime(),
                )
                launcher.launch(permission)
            }
        }
    }
}

/**
 * A press of a button that asks. Android doesn't tell a refusal by the person from one it gives by itself without
 * asking, but the first leaves traces: it changes whether the app should explain the permission, or it at least takes
 * the time to read the question.
 *
 * @param explained whether the app should have explained the permission before asking, which is so after one refusal.
 */
private class ButtonAsk(private val explained: Boolean, private val at: Long) {
    fun wasAnswered(explainedNow: Boolean): Boolean =
        explained || explainedNow || SystemClock.elapsedRealtime() - at > UNASKED_REFUSAL_MILLIS
}

private fun Context.has(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private fun Activity.explains(permission: String): Boolean = shouldShowRequestPermissionRationale(permission)

private const val UNASKED_REFUSAL_MILLIS = 1_000L
