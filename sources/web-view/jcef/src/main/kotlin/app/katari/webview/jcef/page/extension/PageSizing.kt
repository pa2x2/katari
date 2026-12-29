package app.katari.webview.jcef.page.extension

import app.katari.webview.jcef.surface.ViewSize
import org.cef.browser.CefBrowser
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import javax.swing.Timer
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

/**
 * Hands a browser the sizes its page is wanted at, one at a time. Chromium holds a new size back until it has painted
 * the one before, and paints only as something on the page changes, so a page resized twice in a moment could stay at
 * the first of its sizes, or be left unpainted. Here it hears of a size once it has painted the one before, and is asked
 * to paint until it has. Called on any thread.
 *
 * @param wantedSize the size the page is wanted at now, asked anew each time so that of two changes at once the later
 * counts.
 */
internal class PageSizing(private val wantedSize: () -> ViewSize) {
    private val given = AtomicReference(Given(wantedSize(), isPainted = true))
    private var paintsLeft = 0
    private val paints = Timer(PAINT_INTERVAL.inWholeMilliseconds.toInt()) { onPaintDue() }

    /** The browser once it is made, until it closes. One made later starts at the size wanted by then. */
    @Volatile
    var browser: CefBrowser? = null

    /** The size to tell Chromium when it asks for the page's. */
    val size: ViewSize
        get() = given.get().size

    /** Has the page painted again as it is, for a picture that has nothing on it yet. */
    @Synchronized
    fun repaint() {
        paintsLeft = MAX_PAINTS
        given.updateAndGet { it.copy(isPainted = false) }
        update()
    }

    /** Chromium painted the page at [widthPx] by [heightPx]. */
    fun onPaint(widthPx: Int, heightPx: Int) {
        val now = given.get()
        if (now.isPainted || !now.size.fits(widthPx, heightPx)) return
        if (given.compareAndSet(now, now.copy(isPainted = true))) SwingUtilities.invokeLater(::update)
    }

    @Synchronized
    private fun onPaintDue() {
        // A page that never paints, as one whose renderer ended doesn't, takes on its next size all the same
        if (--paintsLeft <= 0) given.updateAndGet { it.copy(isPainted = true) }
        update()
    }

    /** Has the page take on the size it is wanted at now. */
    @Synchronized
    fun update() {
        val browser = browser
        val wanted = wantedSize()
        if (browser == null) {
            given.set(Given(wanted, isPainted = true))
        } else if (given.get().isPainted && wanted != size) {
            given.set(Given(wanted, isPainted = false))
            paintsLeft = MAX_PAINTS
            // The page's screen is as large as the page and changes with it
            browser.notifyScreenInfoChanged()
            browser.wasResized(wanted.width, wanted.height)
        }
        if (given.get().isPainted) {
            paints.stop()
        } else {
            browser?.invalidate()
            paints.start()
        }
    }

    // Chromium rounds the picture to whole pixels
    private fun ViewSize.fits(widthPx: Int, heightPx: Int) =
        abs(widthPx - width * scale) <= 1 && abs(heightPx - height * scale) <= 1

    private data class Given(val size: ViewSize, val isPainted: Boolean)

    private companion object {
        val PAINT_INTERVAL = 100.milliseconds
        const val MAX_PAINTS = 50
    }
}
