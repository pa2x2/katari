package app.katari.webview.jcef.surface

import app.katari.core.common.web.ExtensionPageArea

/** What draws a page: its size and [density] in the window's pixels, and the [area] of the page it shows, null for all. */
internal data class PageSurface(
    val widthPx: Int,
    val heightPx: Int,
    val density: Double,
    val area: ExtensionPageArea?,
)
