package app.katari.webview.jcef.page.extension

import app.katari.core.common.web.ExtensionPageScreen
import app.katari.webview.jcef.page.UnpaintedView
import app.katari.webview.jcef.surface.PageFrame
import app.katari.webview.jcef.surface.PagePointerTarget
import app.katari.webview.jcef.surface.PageSurface
import app.katari.webview.jcef.surface.PaintMemory
import app.katari.webview.jcef.surface.ViewSize
import logcat.LogPriority
import org.cef.browser.CefBrowser
import org.cef.callback.CefDragData
import org.cef.handler.CefNativeRenderHandler
import org.cef.handler.CefRenderHandlerAdapter
import org.cef.handler.CefScreenInfo
import tachiyomi.core.common.util.system.logcat
import java.awt.Point
import java.awt.Rectangle
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent
import java.awt.event.MouseWheelEvent
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities

/**
 * Where an extension page's browser paints and what it asks of the screen: while the page is hidden, nowhere, at a
 * desktop window's size or the one it was [given][resizeHidden]; while a dialog of the app's shows it, the dialog's
 * [frame], with the dialog's mouse and keys going to the browser. Shown whole, the page is laid out at the dialog's
 * size; shown in part, it keeps the size it has hidden. Its extension may read what it paints as well, from a
 * [screen][draw] of its own. It keeps its document, scripts and bridges either way. Shown, hidden and given input on
 * the main thread; Chromium calls in on threads of its own.
 */
internal class ExtensionPageDisplay :
    CefRenderHandlerAdapter(),
    CefNativeRenderHandler,
    PagePointerTarget {
    @Volatile
    private var hiddenSize = UnpaintedView.SIZE

    /** What a showing dialog draws; null while the page is hidden. */
    @Volatile
    var frame: PageFrame? = null
        private set

    /** What the page's extension reads it from as it is painted; null unless it does. */
    private val screen = AtomicReference<ExtensionPageScreen?>()

    private val memory = PaintMemory()

    private val sizing = PageSizing { frame?.size ?: hiddenSize }

    /** The browser once [ExtensionBrowser] has opened it, until it closes. */
    var browser: CefBrowser? by sizing::browser

    // Only on the main thread
    private var surface: PageSurface? = null
    private var onLaidOut: (width: Int, height: Int) -> Unit = { _, _ -> }

    /** The CSS pixel of the page at the surface's top left corner. */
    val origin: Point
        get() = surface?.area?.let { Point(it.left, it.top) } ?: Point()

    override val scale: Double
        get() = (frame?.size ?: hiddenSize).scale

    /**
     * The page keeps the size it has hidden until the dialog has one to [lay it out][layout] at. Shown whole at another
     * size than it has hidden, [onLaidOut] hears its size, until it [has it hidden][resizeHidden] too.
     */
    fun show(onLaidOut: (width: Int, height: Int) -> Unit): PageFrame {
        this.onLaidOut = onLaidOut
        return PageFrame(initialSize = hiddenSize).also {
            frame = it
            // What Chromium painted while the page was hidden went nowhere
            sizing.repaint()
        }
    }

    /** The hidden page's window is [width] by [height] CSS pixels from now on. */
    fun resizeHidden(width: Int, height: Int) {
        hiddenSize = hiddenSize.copy(width = width, height = height)
        sizing.update()
        SwingUtilities.invokeLater { surface?.let { layout(frame ?: return@let, it) } }
    }

    /** Has the page painted for [screen], as it is now and again as it changes. */
    fun draw(screen: ExtensionPageScreen) {
        this.screen.set(screen)
        sizing.repaint()
    }

    fun stopDrawing(screen: ExtensionPageScreen) {
        this.screen.compareAndSet(screen, null)
    }

    /** The dialog drawing [shown] is gone; another may show the page by now. */
    fun hide(shown: PageFrame) {
        shown.release()
        if (frame !== shown) return
        frame = null
        surface = null
        browser?.setFocus(false)
        sizing.update()
    }

    /** Lays the page out for the [surface] of the dialog drawing [shown]. */
    fun layout(shown: PageFrame, surface: PageSurface) {
        if (frame !== shown) return
        this.surface = surface
        val area = surface.area
        if (area == null) {
            shown.size = ViewSize.covering(surface.widthPx, surface.heightPx, surface.density)
            if (shown.size.bounds != hiddenSize.bounds) onLaidOut(shown.size.width, shown.size.height)
        } else {
            // A window too small for the area shows it smaller, whole; rounding to whole pixels takes less than one
            val isTooSmall = surface.widthPx + 1 <= area.width * surface.density
            val scale = if (isTooSmall) surface.widthPx.toDouble() / area.width else surface.density
            shown.size = hiddenSize.copy(scale = scale)
        }
        sizing.update()
    }

    fun setFocus(focused: Boolean) {
        browser?.setFocus(focused)
    }

    override fun send(event: MouseEvent) {
        browser?.sendMouseEvent(event.apply { translatePoint(origin.x, origin.y) })
    }

    override fun send(event: MouseWheelEvent) {
        browser?.sendMouseWheelEvent(event.apply { translatePoint(origin.x, origin.y) })
    }

    fun send(event: KeyEvent) {
        browser?.sendKeyEvent(event)
    }

    override fun getViewRect(browser: CefBrowser): Rectangle = sizing.size.bounds

    override fun getScreenInfo(browser: CefBrowser, screenInfo: CefScreenInfo): Boolean {
        sizing.size.describe(screenInfo)
        return true
    }

    override fun getDeviceScaleFactor(browser: CefBrowser): Double = sizing.size.scale

    override fun getScreenPoint(browser: CefBrowser, viewPoint: Point): Point = Point(viewPoint)

    override fun onPopupShow(browser: CefBrowser, show: Boolean) {
        frame?.onPopupShow(browser, show)
    }

    override fun onPopupSize(browser: CefBrowser, size: Rectangle) {
        frame?.onPopupSize(browser, size)
    }

    override fun onPaintWithSharedMem(
        browser: CefBrowser,
        popup: Boolean,
        dirtyRectsCount: Int,
        sharedMemName: String,
        sharedMemHandle: Long,
        width: Int,
        height: Int,
    ) {
        frame?.onPaintWithSharedMem(
            browser,
            popup,
            dirtyRectsCount,
            sharedMemName,
            sharedMemHandle,
            width,
            height,
        )
        if (popup) return
        screen.get()?.let { screen ->
            memory.read(sharedMemName, sharedMemHandle, width, height, dirtyRectsCount) { pixels, _ ->
                try {
                    screen.onPainted(pixels, width, height)
                } catch (e: Throwable) {
                    // Thrown on, it would end JCEF's connection to Chromium, and every page with it
                    logcat(LogPriority.ERROR, e) { "An extension's screen failed and is drawn on no more" }
                    stopDrawing(screen)
                }
            }
        }
        sizing.onPaint(width, height)
    }

    override fun onCursorChange(browser: CefBrowser, cursorType: Int): Boolean =
        frame?.onCursorChange(browser, cursorType) ?: false

    override fun startDragging(browser: CefBrowser, dragData: CefDragData, mask: Int, x: Int, y: Int): Boolean =
        frame?.startDragging(browser, dragData, mask, x, y) ?: false

    // Each frame frees its own pictures as its dialog closes
    override fun disposeNativeResources() = Unit
}
