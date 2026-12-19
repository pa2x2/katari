package app.katari.showcase.desktop.driver

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.toSize
import java.awt.GraphicsEnvironment
import java.awt.Point
import java.awt.Rectangle
import java.awt.Robot
import java.awt.Window
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import java.awt.event.WindowEvent
import java.util.concurrent.atomic.AtomicReference
import javax.swing.SwingUtilities
import kotlin.math.abs

/**
 * The desktop app under capture, as scenes drive it: through the screen and keyboard as a person would, with the
 * windows' accessibility trees standing in for eyes. Everything that reads AWT state runs on the AWT thread; the scene
 * itself runs on a thread of its own and waits.
 */
internal object Desktop {
    private val robot by lazy { Robot() }

    /** The app's main window, once it shows anything. */
    fun mainWindow(timeoutMs: Long = TIMEOUT_MS): Window = awaitValue("the app's main window", timeoutMs) {
        Window.getWindows().firstOrNull { it is ComposeWindow && it.isShowing && nodesOf(it).size > 1 }
    }

    /** A showing window of the app other than [mainWindow], such as picture-in-picture. */
    fun otherWindow(): Window {
        val main = mainWindow()
        return awaitValue("a second window") {
            Window.getWindows().firstOrNull { it is ComposeWindow && it.isShowing && it !== main }
        }
    }

    /** Gives [window] the size, in device pixels, that captures of it come out at, at the screen's top left. */
    fun resize(window: Window, width: Int, height: Int) = onAwt {
        val scale = window.graphicsConfiguration.defaultTransform.scaleX
        window.setBounds(0, 0, (width / scale).toInt(), (height / scale).toInt())
        window.validate()
    }

    @IgnorableReturnValue
    fun find(selector: Selector, timeoutMs: Long = TIMEOUT_MS): Node =
        awaitValue(selector.toString(), timeoutMs) { allNodes().firstOrNull(selector::matches) }

    fun has(selector: Selector): Boolean = onAwt { allNodes().any(selector::matches) }

    fun awaitGone(selector: Selector, timeoutMs: Long = TIMEOUT_MS) {
        awaitValue("$selector to go", timeoutMs) { if (allNodes().none(selector::matches)) Unit else null }
    }

    /** Clicks the node [selector] finds once it is enabled, as a person waits for a button to become clickable. */
    fun click(selector: Selector, timeoutMs: Long = TIMEOUT_MS) = click(steadyBounds(selector.enabled(), timeoutMs))

    /**
     * Clicks the node [selector] finds among controls that hide while left alone, such as the player's: before each look
     * the pointer moves across [window], which shows them again as a person's mouse does. Resting on the control it
     * clicks, the pointer then keeps them up.
     */
    fun clickHidingControl(window: Window, selector: Selector, timeoutMs: Long = TIMEOUT_MS) {
        val enabled = selector.enabled()
        val bounds = onAwt { Rectangle(window.locationOnScreen, window.size) }
        var side = 1
        // No waitForIdle after the move: a playing video keeps the event queue from ever emptying, so the wait lasts
        // until its own time limit, seconds on Xvfb, and the controls the move showed have hidden again by then.
        val moveAcross = {
            side = -side
            robot.mouseMove(bounds.x + bounds.width / 2 + side * POINTER_SWING_PX, bounds.y + bounds.height / 3)
        }
        val _ = awaitValue(enabled.toString(), timeoutMs, beforeEachLook = moveAcross) {
            allNodes().firstOrNull(enabled::matches)
        }
        click(steady { find(enabled).bounds })
    }

    /** Clicks the point at the given fractions of [window]'s width and height. */
    fun clickAt(window: Window, x: Float, y: Float, button: Int = InputEvent.BUTTON1_DOWN_MASK) {
        val bounds = onAwt { Rectangle(window.locationOnScreen, window.size) }
        click(Point(bounds.x + (bounds.width * x).toInt(), bounds.y + (bounds.height * y).toInt()), button)
    }

    fun rightClickAt(window: Window, x: Float, y: Float) = clickAt(window, x, y, InputEvent.BUTTON3_DOWN_MASK)

    /**
     * Clicks the point at the given fractions of the main window until [shown] is on screen, as for a reader's menus,
     * which a click shows and the next hides: one click may land before the screen takes clicks.
     */
    fun clickToShow(x: Float, y: Float, shown: Selector) = clickUntil(x, y, "$shown to show") { has(shown) }

    /** As [clickToShow], until [shown] is gone. */
    fun clickToHide(x: Float, y: Float, shown: Selector) = clickUntil(x, y, "$shown to hide") { !has(shown) }

    private fun clickUntil(x: Float, y: Float, what: String, done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (!done()) {
            if (System.currentTimeMillis() > deadline) throw SceneFailure("Clicking never got $what")
            clickAt(mainWindow(), x, y)
            Thread.sleep(TOGGLE_WAIT_MS)
        }
    }

    /** Presses [keys] together, such as Shift and Slash for `?`, and lets go of them in reverse. */
    fun press(vararg keys: Int) {
        keys.forEach(robot::keyPress)
        robot.delay(KEY_HOLD_MS)
        keys.reversed().forEach(robot::keyRelease)
        robot.waitForIdle()
    }

    fun pressEscape() = press(KeyEvent.VK_ESCAPE)

    /** Replaces the text of the field [selector] finds, as the field's own accessibility does for assistive tools. */
    fun enterText(selector: Selector, text: String) {
        val field = find(selector)
        onAwt {
            val editable = field.context.accessibleEditableText ?: throw SceneFailure("$selector takes no text")
            editable.setTextContents(text)
        }
    }

    /**
     * Moves the slider [selector] finds to [value], as an assistive tool sets a slider: exactly, where a drag lands on
     * whatever its pixel stands for.
     */
    fun setProgress(selector: Selector, value: Float) {
        val slider = find(selector)
        val done = onAwt {
            val action = slider.semantics?.getOrNull(SemanticsActions.SetProgress)
                ?: throw SceneFailure("$selector can't be set")
            action.action?.invoke(value) == true
        }
        if (!done) throw SceneFailure("$selector refused $value")
    }

    /**
     * Scrolls the list holding the node [selector] finds until that node is at the top of what the list shows, or the
     * list's end stops it short, as an assistive tool scrolls a list. The list plays a scroll out as an animation, which
     * the next scroll cuts short, and a row that has just opened can still be moving the node, so each scroll starts
     * from where the node has come to rest and the scrolls go on until none is left.
     */
    fun scrollToTop(selector: Selector) {
        var offset = restingOffset(selector)
        repeat(MAX_ALIGNING_SCROLLS) {
            if (abs(offset) < ALIGNED_PX) return
            val target = find(selector)
            if (!onAwt { scrollAction(listHolding(target, selector), selector)(0f, offset) }) {
                throw SceneFailure("The list holding $selector didn't scroll")
            }
            val next = restingOffset(selector)
            // A list at its end takes no more of the scroll.
            if (abs(next - offset) < ALIGNED_PX) return
            offset = next
        }
        throw SceneFailure("$selector never came to rest at the top of its list")
    }

    /**
     * Scrolls the list holding the node [anchor] finds down, most of its height at a time, until [target] is laid out,
     * and then brings [target] to the top as [scrollToTop] does, as an assistive tool pages through a list. A list leaves
     * the rows it hasn't reached out of the tree, so they can't be found before. How far paging gets depends on how much
     * of each page's animation played out before the next, so the list never stays where paging left it.
     */
    fun scrollDownTo(anchor: Selector, target: Selector) {
        val anchorNode = find(anchor)
        // The anchor scrolls away with the first page, but the list's action keeps scrolling the list.
        val (page, scrollBy) = onAwt {
            val list = listHolding(anchorNode, anchor)
            list.compose.size.height * PAGE_SHARE to scrollAction(list, anchor)
        }
        for (pagesScrolled in 0..MAX_PAGES) {
            if (has(target)) return scrollToTop(target)
            if (pagesScrolled == MAX_PAGES) break
            if (!onAwt { scrollBy(0f, page) }) throw SceneFailure("The list holding $anchor ended before $target")
            settle(PAGE_SETTLE_MS)
        }
        throw SceneFailure("Scrolling never reached $target")
    }

    /**
     * How far below the top of what its list shows the node [selector] finds sits, in device pixels, once it stops
     * moving.
     */
    private fun restingOffset(selector: Selector): Float = steady {
        val target = find(selector)
        onAwt { target.compose.positionInRoot.y - shownTop(listHolding(target, selector)) }
    }

    /**
     * Where what [list] shows starts, in the window's device pixels. A screen's list runs on under its app bar, which
     * the kit tags, so what it shows starts below that bar.
     */
    private fun shownTop(list: Node): Float {
        val listArea = list.compose.area
        return nodesOf(list.window)
            .filter { it.testTag == APP_BAR_TAG }
            .map { it.compose.area }
            .filter { bar -> bar.overlaps(listArea) && bar.top <= listArea.top }
            .maxOfOrNull(Rect::bottom)
            ?: listArea.top
    }

    private fun listHolding(node: Node, selector: Selector): Node =
        generateSequence(node.parent, Node::parent)
            .firstOrNull { it.semantics?.getOrNull(SemanticsActions.ScrollBy) != null }
            ?: throw SceneFailure("No list holds $selector")

    private fun scrollAction(list: Node, selector: Selector): (Float, Float) -> Boolean =
        list.semantics?.getOrNull(SemanticsActions.ScrollBy)?.action
            ?: throw SceneFailure("The list holding $selector can't scroll")

    private val Node.compose: SemanticsNode
        get() = semanticsNode ?: throw SceneFailure("$this isn't drawn by Compose")

    /** Where the node is laid out in the window, unclipped by the list it scrolls in, in device pixels. */
    private val SemanticsNode.area: Rect get() = Rect(positionInRoot, size.toSize())

    /** Waits for the app to handle what is queued, and for images loaded over the network to fade in. */
    fun settle(extraMs: Long = SETTLE_MS) {
        robot.waitForIdle()
        Thread.sleep(extraMs)
    }

    /**
     * Moves the pointer off every window, so no control under it shows its hover state or tooltip in a capture. The
     * screen is larger than the windows the scenes size, so its top right corner is free.
     */
    fun parkPointer() {
        val screen = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds
        robot.mouseMove(screen.x + screen.width - 1, screen.y)
        robot.waitForIdle()
    }

    /** Closes the app's windows as their close buttons would, which ends the app as a person closing it does. */
    fun closeApp() = onAwt {
        Window.getWindows().filter { it.isShowing }.forEach { window ->
            window.dispatchEvent(WindowEvent(window, WindowEvent.WINDOW_CLOSING))
        }
    }

    internal fun allNodes(): List<Node> = Window.getWindows().filter { it.isShowing }.flatMap(::nodesOf)

    private fun click(bounds: Rectangle, button: Int = InputEvent.BUTTON1_DOWN_MASK) =
        click(Point(bounds.centerX.toInt(), bounds.centerY.toInt()), button)

    private fun click(point: Point, button: Int) {
        robot.mouseMove(point.x, point.y)
        robot.delay(POINTER_SETTLE_MS)
        robot.mousePress(button)
        robot.delay(CLICK_HOLD_MS)
        robot.mouseRelease(button)
        robot.waitForIdle()
    }

    /**
     * Where the node [selector] finds comes to rest. Lists and sheets animate their rows into place, so a node found
     * the moment it appears may still be moving, and a click at where it was lands on nothing.
     */
    private fun steadyBounds(selector: Selector, timeoutMs: Long): Rectangle {
        find(selector, timeoutMs)
        return steady { find(selector).bounds }
    }

    /** What [read] gives once it stops changing, or the latest reading when it is still changing at the time limit. */
    private fun <T> steady(read: () -> T): T {
        var value = read()
        var steadySamples = 0
        val deadline = System.currentTimeMillis() + STEADY_TIMEOUT_MS
        while (steadySamples < STEADY_SAMPLES && System.currentTimeMillis() < deadline) {
            Thread.sleep(STEADY_INTERVAL_MS)
            val next = read()
            steadySamples = if (next == value) steadySamples + 1 else 0
            value = next
        }
        return value
    }

    private fun <T : Any> awaitValue(
        what: String,
        timeoutMs: Long = TIMEOUT_MS,
        beforeEachLook: () -> Unit = {},
        read: () -> T?,
    ): T {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            beforeEachLook()
            onAwt(read)?.let { return it }
            if (System.currentTimeMillis() > deadline) throw SceneFailure("Nothing on screen matches $what")
            Thread.sleep(POLL_MS)
        }
    }

    fun <T> onAwt(block: () -> T): T {
        if (SwingUtilities.isEventDispatchThread()) return block()
        val result = AtomicReference<Result<T>>()
        SwingUtilities.invokeAndWait { result.set(runCatching(block)) }
        return result.get().getOrThrow()
    }

    private const val TIMEOUT_MS = 30_000L
    private const val POLL_MS = 200L
    private const val SETTLE_MS = 1_500L
    private const val POINTER_SETTLE_MS = 50
    private const val CLICK_HOLD_MS = 40

    // Far past the few dp a resting pointer may drift without it counting as a move.
    private const val POINTER_SWING_PX = 40
    private const val KEY_HOLD_MS = 40
    private const val STEADY_INTERVAL_MS = 100L
    private const val STEADY_SAMPLES = 2
    private const val STEADY_TIMEOUT_MS = 2_000L
    private const val TOGGLE_WAIT_MS = 1_000L
    private const val PAGE_SHARE = 0.8f
    private const val MAX_PAGES = 20
    private const val PAGE_SETTLE_MS = 300L
    private const val MAX_ALIGNING_SCROLLS = 5

    /** How close to the top, in device pixels, a node counts as at it: layout places nodes on whole pixels. */
    private const val ALIGNED_PX = 0.5f

    /** The tag the kit gives a screen's app bar. */
    private const val APP_BAR_TAG = "app_bar"
}

/** What a scene expected and didn't find; the runner reports it with a screenshot. */
internal class SceneFailure(message: String) : Exception(message)
