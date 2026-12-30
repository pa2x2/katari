package app.katari.presentation.kit.window

import android.view.ViewGroup
import android.view.Window
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.roundToInt

/**
 * Keeps this window's text and controls clear of the edges a TV may cut off, while backgrounds, pages and videos still
 * reach them: the content is told the edges hold system bars and a display cutout, neither of which a TV has, so
 * screens stay inside them as they do on a phone. For the window of an activity or of a dialog that covers the screen,
 * once its content is set, and only on a TV.
 */
fun Window.addTvScreenMargins() {
    val content = decorView.findViewById<ViewGroup>(android.R.id.content) ?: return
    val density = context.resources.displayMetrics.density
    val side = (SIDE_DP * density).roundToInt()
    val end = (END_DP * density).roundToInt()
    val margins = mapOf(
        WindowInsetsCompat.Type.statusBars() to Insets.of(0, end, 0, 0),
        WindowInsetsCompat.Type.navigationBars() to Insets.of(0, 0, 0, end),
        // Not bars, which the home screen keeps its own background clear of
        WindowInsetsCompat.Type.displayCutout() to Insets.of(side, 0, side, 0),
    )
    ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
        val widened = WindowInsetsCompat.Builder(insets).apply {
            margins.forEach { (edge, margin) ->
                setInsets(edge, margin)
                setInsetsIgnoringVisibility(edge, margin)
                setVisible(edge, true)
            }
        }.build()
        ViewCompat.onApplyWindowInsets(view, widened)
    }
    ViewCompat.requestApplyInsets(content)
}

// Android's own advice for TV layouts: a twentieth of a 960 × 540 dp screen on each side
private const val SIDE_DP = 48
private const val END_DP = 27
