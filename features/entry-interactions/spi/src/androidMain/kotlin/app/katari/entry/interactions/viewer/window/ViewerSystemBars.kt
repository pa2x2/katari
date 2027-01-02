package app.katari.entry.interactions.viewer.window

import android.view.Window
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle

/**
 * Android's system bars over a viewer. Bars kept visible float over the edge-to-edge content, so their icons follow how
 * light that is rather than the app's theme, and over pictures the content sampled behind them.
 */
internal class ViewerSystemBars(window: Window, lifecycle: Lifecycle) {
    private val controller = WindowCompat.getInsetsController(window, window.decorView)
    private val appUsesDarkStatusBarIcons = controller.isAppearanceLightStatusBars
    private val appUsesDarkNavigationBarIcons = controller.isAppearanceLightNavigationBars
    private val contentSampler = SystemBarContentSampler(window, lifecycle, onContentChanged = ::applyIconAppearance)

    private var bars: ViewerBars? = null
    private var asked = false

    init {
        window.isNavigationBarContrastEnforced = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    fun show(bars: ViewerBars?) {
        this.bars = bars
        asked = true
        apply()
    }

    /** Shows and hides the bars again, as rotations and other windows can show them. */
    fun apply() {
        // The viewer asks once it is composed, and bars shown until then would flash
        if (!asked) return
        val bars = bars
        show(WindowInsetsCompat.Type.statusBars(), bars?.statusBar != false)
        show(WindowInsetsCompat.Type.navigationBars(), bars?.navigationBar != false)
        contentSampler.setEnabled(bars?.overPictures == true && (bars.statusBar || bars.navigationBar))
        applyIconAppearance()
    }

    fun release() {
        contentSampler.setEnabled(false)
    }

    private fun show(type: Int, visible: Boolean) {
        if (visible) controller.show(type) else controller.hide(type)
    }

    private fun applyIconAppearance() {
        val overPictures = bars?.overPictures == true
        val contentIsLight = bars?.contentIsLight
        controller.isAppearanceLightStatusBars = contentSampler.statusBarContentIsLight.takeIf { overPictures }
            ?: contentIsLight
            ?: appUsesDarkStatusBarIcons
        controller.isAppearanceLightNavigationBars = contentSampler.navigationBarContentIsLight.takeIf { overPictures }
            ?: contentIsLight
            ?: appUsesDarkNavigationBarIcons
    }
}
