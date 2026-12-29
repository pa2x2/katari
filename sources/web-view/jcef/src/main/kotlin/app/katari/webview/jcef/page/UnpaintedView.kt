package app.katari.webview.jcef.page

import app.katari.core.common.web.ExtensionPageWindow
import app.katari.webview.jcef.surface.ViewSize
import org.cef.browser.CefBrowser
import org.cef.handler.CefNativeRenderHandler
import org.cef.handler.CefRenderHandlerAdapter
import org.cef.handler.CefScreenInfo
import java.awt.Point
import java.awt.Rectangle

/**
 * The view of a browser nothing draws: a desktop window's size for the page to lay out in and its scripts to read, and
 * paints that are dropped. The page stays visible to Chromium, which would otherwise slow its timers down.
 */
internal class UnpaintedView :
    CefRenderHandlerAdapter(),
    CefNativeRenderHandler {
    override fun getViewRect(browser: CefBrowser): Rectangle = SIZE.bounds

    override fun getScreenInfo(browser: CefBrowser, screenInfo: CefScreenInfo): Boolean {
        SIZE.describe(screenInfo)
        return true
    }

    override fun getDeviceScaleFactor(browser: CefBrowser): Double = SIZE.scale

    override fun getScreenPoint(browser: CefBrowser, viewPoint: Point): Point = Point(viewPoint)

    override fun onPaintWithSharedMem(
        browser: CefBrowser,
        popup: Boolean,
        dirtyRectsCount: Int,
        sharedMemName: String,
        sharedMemHandle: Long,
        width: Int,
        height: Int,
    ) = Unit

    override fun disposeNativeResources() = Unit

    companion object {
        /** A page's size where nothing gives it another. */
        val SIZE = ViewSize(ExtensionPageWindow.WIDTH, ExtensionPageWindow.HEIGHT, scale = 1.0)
    }
}
