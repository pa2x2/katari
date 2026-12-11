package eu.kanade.tachiyomi.ui.reader.viewer

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import androidx.annotation.IntRange
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.isVisible
import app.katari.entry.interactions.reader.eink.EInkRefreshState
import app.katari.entry.interactions.reader.eink.ReaderEInkScreen
import app.katari.entry.interactions.runtime.EntryInteractionTheme
import app.katari.presentation.kit.progress.CombinedCircularProgressIndicator

/** The progress of the chapter the reader opens, over its pages until the viewer has them. */
internal class ReaderProgressIndicator(
    context: Context,
    private val eInkRefresh: EInkRefreshState,
) : AbstractComposeView(context) {

    init {
        layoutParams = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER)
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
    }

    private var progress by mutableFloatStateOf(0f)

    @Composable
    override fun Content() {
        EntryInteractionTheme {
            ReaderEInkScreen(eInkRefresh) {
                CombinedCircularProgressIndicator(progress = { progress })
            }
        }
    }

    fun show() {
        isVisible = true
    }

    fun hide() {
        isVisible = false
    }

    fun setProgress(@IntRange(from = 0, to = 100) progress: Int) {
        this.progress = progress / 100f
    }
}
