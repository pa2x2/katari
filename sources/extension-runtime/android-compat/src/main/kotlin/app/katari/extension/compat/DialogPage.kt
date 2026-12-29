package app.katari.extension.compat

import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import app.katari.core.common.web.ExtensionPageArea
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The web view an extension put in a dialog, and the [area] of its page the views around it let through, null for all
 * of it. Extensions show a captcha alone by moving their web view under a smaller view, which clips it.
 *
 * @property isVisible whether any of the web view is on screen, as an extension may keep it hidden until it has loaded.
 */
class DialogPage private constructor(val webView: WebView, val area: ExtensionPageArea?, val isVisible: Boolean) {

    companion object {
        /** The web view in [content], a dialog's laid out views; null without one. */
        @JvmStatic
        fun of(content: ViewGroup): DialogPage? =
            findShown(content, Rect(0, 0, content.width, content.height), content.resources.displayMetrics.density)
                ?: findAny(content)?.let { DialogPage(it, area = null, isVisible = false) }

        /** The first web view shown in [view], [visible] being the part of [view] that is on screen, in its pixels. */
        private fun findShown(view: View, visible: Rect, density: Float): DialogPage? {
            if (view.visibility != View.VISIBLE) return null
            if (view is WebView) return DialogPage(view, view.shownArea(visible, density), isVisible = true)
            if (view !is ViewGroup) return null
            return (0..<view.childCount).firstNotNullOfOrNull { index ->
                val child = view.getChildAt(index)
                val inChild = Rect(visible)
                inChild.offset(-child.x.roundToInt(), -child.y.roundToInt())
                if (inChild.intersect(0, 0, child.width, child.height)) findShown(child, inChild, density) else null
            }
        }

        private fun findAny(view: View): WebView? = when (view) {
            is WebView -> view
            is ViewGroup -> (0..<view.childCount).firstNotNullOfOrNull { findAny(view.getChildAt(it)) }
            else -> null
        }

        private fun WebView.shownArea(visible: Rect, density: Float): ExtensionPageArea? {
            if (visible.width() == width && visible.height() == height) return null
            val left = floor(visible.left / density).toInt()
            val top = floor(visible.top / density).toInt()
            return ExtensionPageArea(
                left = left,
                top = top,
                width = ceil(visible.right / density).toInt() - left,
                height = ceil(visible.bottom / density).toInt() - top,
            )
        }
    }
}
