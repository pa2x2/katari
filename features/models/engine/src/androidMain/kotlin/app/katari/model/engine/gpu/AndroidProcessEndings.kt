package app.katari.model.engine.gpu

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.os.Build
import android.os.Process
import dev.zacsweers.metro.Inject

/**
 * Android ends processes without telling them, so a run left unfinished only counts as a crash when Android's record of
 * the process says it crashed in native code. Those records came with Android 11; before it, any unfinished run counts.
 */
@Inject
class AndroidProcessEndings(private val application: Application) : ProcessEndings {
    override val currentProcessId: Long
        get() = Process.myPid().toLong()

    override fun crashed(processId: Long): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return true
        val activityManager = application.getSystemService(ActivityManager::class.java) ?: return true
        return activityManager.getHistoricalProcessExitReasons(application.packageName, processId.toInt(), 1)
            .firstOrNull()
            ?.let { it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE }
            ?: true
    }

    override fun onQuit(action: () -> Unit) = Unit
}
