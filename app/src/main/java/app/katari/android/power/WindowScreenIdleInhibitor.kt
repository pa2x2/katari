package app.katari.android.power

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.view.Window
import android.view.WindowManager
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.power.ScreenIdleInhibitor
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.util.WeakHashMap

/**
 * Android: the activity window's keep-screen-on flag, set while any hold on that window is open. The system honours it
 * only while the window is visible, so a stopped activity lets the screen turn off with no hold closed. A context that
 * isn't an activity's has no window to keep on. The flag is changed on the main thread, where holds are usually taken.
 */
@SingleIn(AppScope::class)
@Inject
class WindowScreenIdleInhibitor : ScreenIdleInhibitor {
    private val main = Handler(Looper.getMainLooper())

    // Confined to the main thread
    private val holds = WeakHashMap<Window, Int>()

    override fun keepAwake(window: PlatformContext, reason: String): AutoCloseable {
        val target = window.activity?.window ?: return AutoCloseable {}
        onMain { change(target, +1) }
        var closed = false
        return AutoCloseable {
            onMain {
                if (!closed) {
                    closed = true
                    change(target, -1)
                }
            }
        }
    }

    private fun change(window: Window, by: Int) {
        val count = (holds[window] ?: 0) + by
        if (count > 0) holds[window] = count else holds.remove(window)
        when {
            count == 1 && by > 0 -> window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            count == 0 -> window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }
}

private val Context.activity: Activity?
    get() = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.activity
        else -> null
    }
