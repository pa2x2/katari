package eu.kanade.tachiyomi.ui.webview.browser

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.webkit.WebView
import androidx.compose.ui.geometry.Offset
import app.katari.presentation.kit.gesture.RemotePointerTarget
import app.katari.presentation.kit.gesture.RemotePress

/**
 * A TV remote's pointer over a page: its clicks reach the page as a finger's, which is what mobile sites expect and
 * what human checks accept, and its scrolling as a mouse wheel's, which also scrolls a part of the page.
 */
internal class WebViewPointerTarget(private val webView: () -> WebView?) : RemotePointerTarget {
    private var pressedAt = 0L

    override val isAtTop: Boolean
        get() = webView()?.canScrollVertically(-1) != true

    override fun press(step: RemotePress, at: Offset) {
        if (step == RemotePress.Down) pressedAt = SystemClock.uptimeMillis()
        touch(
            action = when (step) {
                RemotePress.Down -> MotionEvent.ACTION_DOWN
                RemotePress.Up -> MotionEvent.ACTION_UP
                RemotePress.Cancel -> MotionEvent.ACTION_CANCEL
            },
            at = at,
        )
    }

    override fun drag(at: Offset) = touch(MotionEvent.ACTION_MOVE, at)

    private fun touch(action: Int, at: Offset) {
        val event = MotionEvent.obtain(pressedAt, SystemClock.uptimeMillis(), action, at.x, at.y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        webView()?.dispatchTouchEvent(event)
        event.recycle()
    }

    override fun scroll(at: Offset, by: Offset) {
        val view = webView() ?: return
        val wheel = ViewConfiguration.get(view.context)
        val now = SystemClock.uptimeMillis()
        val pointer = MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_MOUSE }
        val position = MotionEvent.PointerCoords().apply {
            x = at.x
            y = at.y
            setAxisValue(MotionEvent.AXIS_HSCROLL, by.x / wheel.scaledHorizontalScrollFactor)
            // A wheel turned away from the hand scrolls up
            setAxisValue(MotionEvent.AXIS_VSCROLL, -by.y / wheel.scaledVerticalScrollFactor)
        }
        val event = MotionEvent.obtain(
            now, now, MotionEvent.ACTION_SCROLL, 1, arrayOf(pointer), arrayOf(position),
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
        )
        view.dispatchGenericMotionEvent(event)
        event.recycle()
    }
}
