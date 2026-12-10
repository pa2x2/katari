package app.katari.android.eink

import android.view.View
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.lang.reflect.Method

/**
 * A full refresh of the e-ink panel that the Android build of an e-ink device adds for apps, found by reflection since
 * Android has no such API. Each asks once for a full update of a view's area and leaves how the panel updates
 * otherwise as the person set it on the device.
 *
 * The methods and update modes come from KOReader's Android launcher (github.com/koreader/android-luajit-launcher,
 * `device/epd`, MIT licence). None has been tried on a device here.
 */
internal sealed interface EInkPanelRefreshHook {
    fun refresh(view: View)

    /** Onyx BOOX: `View.refreshScreen(left, top, width, height, mode)`. */
    class Onyx(private val refreshScreen: Method) : EInkPanelRefreshHook {
        override fun refresh(view: View) {
            refreshScreen.invoke(view, 0, 0, view.width, view.height, ONYX_FULL_GC16_WAIT)
        }
    }

    /** Netronix boards, as in Tolino and Nook readers: `View.postInvalidateDelayed(delay, l, t, r, b, mode)`. */
    class Netronix(private val postInvalidateDelayed: Method) : EInkPanelRefreshHook {
        override fun refresh(view: View) {
            postInvalidateDelayed.invoke(view, 0L, 0, 0, view.width, view.height, NETRONIX_FULL_GC16)
        }
    }

    /** Older Rockchip boards, as in Boyue and Likebook readers: `View.requestEpdMode(EINK_MODE.EPD_FULL, true)`. */
    class Rockchip(private val requestEpdMode: Method, private val fullMode: Any) : EInkPanelRefreshHook {
        override fun refresh(view: View) {
            requestEpdMode.invoke(view, fullMode, true)
        }
    }

    /** Rockchip RK35xx boards, as in Xiaomi readers: the `eink` system service's `sendOneFullFrame()`. */
    class EinkManager(private val sendOneFullFrame: Method) : EInkPanelRefreshHook {
        override fun refresh(view: View) {
            sendOneFullFrame.invoke(view.context.getSystemService(EINK_SERVICE))
        }
    }

    companion object {
        // Full update (32), wait for it (64), GC16 waveform (2)
        private const val ONYX_FULL_GC16_WAIT = 98

        // Full update (32), GC16 waveform (2)
        private const val NETRONIX_FULL_GC16 = 34
        private const val EINK_SERVICE = "eink"

        /** The hook this device offers, or null; looked up once. */
        val device: EInkPanelRefreshHook? by lazy {
            sequenceOf(::onyx, ::netronix, ::rockchip, ::einkManager).firstNotNullOfOrNull { lookUp ->
                try {
                    lookUp()
                } catch (_: ReflectiveOperationException) {
                    null
                }
            }
        }

        private fun onyx() = Onyx(View::class.java.getMethod("refreshScreen", *ints(5)))

        private fun netronix() = Netronix(
            View::class.java.getMethod("postInvalidateDelayed", Long::class.javaPrimitiveType, *ints(5)),
        )

        private fun rockchip(): Rockchip {
            val modes = Class.forName("android.view.View\$EINK_MODE")
            val full = modes.enumConstants.orEmpty().firstOrNull { (it as Enum<*>).name == "EPD_FULL" }
                ?: throw NoSuchFieldException("EPD_FULL")
            return Rockchip(View::class.java.getMethod("requestEpdMode", modes, Boolean::class.javaPrimitiveType), full)
        }

        private fun einkManager() =
            EinkManager(Class.forName("android.os.EinkManager").getDeclaredMethod("sendOneFullFrame"))

        private fun ints(count: Int) = Array(count) { Int::class.javaPrimitiveType }
    }
}

/** Refreshes [view]'s panel, logging instead of crashing the reader where the device's build answers otherwise. */
internal fun EInkPanelRefreshHook.refreshSafely(view: View) {
    try {
        refresh(view)
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "E-ink panel refresh failed" }
    }
}
