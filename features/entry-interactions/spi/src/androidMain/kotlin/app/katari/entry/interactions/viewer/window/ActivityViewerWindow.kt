package app.katari.entry.interactions.viewer.window

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEvent
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.activityOrientation

/** [activity]'s window as the viewer that fills it asks things of it. */
internal class ActivityViewerWindow(private val activity: ComponentActivity) : ViewerWindow {
    val systemBars = ViewerSystemBars(activity.window, activity.lifecycle)

    val selectionToolbarAvoidance = SelectionToolbarAvoidance()

    var webPage: String? = null
        private set

    private var onKey: ((KeyEvent) -> Boolean)? = null

    override fun showBars(bars: ViewerBars?) = systemBars.show(bars)

    override fun turnTo(orientation: ReaderOrientation) {
        val requested = orientation.activityOrientation
        if (activity.requestedOrientation != requested) activity.requestedOrientation = requested
    }

    override fun setBrightness(brightness: Float?) {
        val window = activity.window
        window.attributes = window.attributes.apply {
            screenBrightness = brightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }

    override fun takeKeys(onKey: (KeyEvent) -> Boolean): AutoCloseable {
        this.onKey = onKey
        return AutoCloseable { if (this.onKey === onKey) this.onKey = null }
    }

    override fun keepSelectionToolbarOff(bounds: Rect?) = selectionToolbarAvoidance.updateBounds(bounds)

    override fun setWebPage(url: String?) {
        webPage = url
    }

    fun onKey(event: KeyEvent): Boolean = onKey?.invoke(event) == true
}
