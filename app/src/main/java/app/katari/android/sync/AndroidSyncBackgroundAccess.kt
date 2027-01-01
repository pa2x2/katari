package app.katari.android.sync

import android.app.ActivityManager
import android.app.Application
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import app.katari.sync.client.trigger.SyncBackgroundAccess
import dev.zacsweers.metro.Inject
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/** Android stops an app the person left, so the live channel stays open under [InstantSyncService]. */
@Inject
class AndroidSyncBackgroundAccess(private val application: Application) : SyncBackgroundAccess {
    override fun keepConnected(connected: Boolean) {
        val intent = Intent(application, InstantSyncService::class.java)
        if (!connected) {
            application.stopService(intent)
            return
        }
        try {
            ContextCompat.startForegroundService(application, intent)
        } catch (e: IllegalStateException) {
            // Android 12 and later refuse it from the background unless battery optimisation is off; the app's next
            // opening starts it.
            logcat(LogPriority.WARN, e) { "Instant sync not started" }
        }
    }

    override fun allowsBackgroundSync(): Boolean {
        val powerSaving = application.getSystemService<PowerManager>()?.isPowerSaveMode == true
        val restricted = application.getSystemService<ActivityManager>()?.isBackgroundRestricted == true
        return !powerSaving && !restricted
    }
}
