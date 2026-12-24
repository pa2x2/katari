package app.katari.presentation.kit.focus

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import app.katari.presentation.kit.shortcut.KeyPress
import app.katari.presentation.kit.shortcut.KeyboardShortcutRegistry
import app.katari.presentation.kit.shortcut.LocalKeyboardShortcuts
import app.katari.presentation.kit.shortcut.toKeyPress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * [content] as the app's window, or as an overlay over it, that the keyboard moves through (see [FocusRoot]). An
 * [overlay], such as a sheet or a dialog, takes the keyboard as it opens, where that is in use, and gives it back to
 * the control it was opened from as it closes. One drawn in the window of what it covers, such as a reader's side
 * panel, is [closed]: focus doesn't leave it for what is behind. What is focused in it shows the [FocusFrame].
 */
@Composable
internal fun FocusRootScope(
    overlay: Boolean,
    closed: Boolean = false,
    content: @Composable (FocusRoot) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val inputModes = LocalInputModeManager.current
    val scope = rememberCoroutineScope()
    val ownArrows = LocalKeyboardShortcuts.current == null
    val root =
        remember(focusManager, inputModes) { FocusRoot(focusManager, inputModes, scope, overlay, closed, ownArrows) }
    if (overlay) {
        val under = LocalFocusRoot.current
        val opener = remember { under?.current?.takeIf { inputModes.inputMode == InputMode.Keyboard } }
        DisposableEffect(root) {
            under?.onOverlayOpened(root, opener)
            onDispose {
                under?.onOverlayClosed(root)
                if (opener != null) under?.giveBack(opener)
            }
        }
        LaunchedEffect(root) { root.takeKeyboard() }
    }
    KeysWithoutFocus(root, isAppWindow = !overlay)
    val seesPresses = overlay || !LocalPressesPassThrough.current
    Box(
        modifier = if (seesPresses) root.modifier.then(root.pressObserver) else root.modifier,
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalFocusRoot provides root, LocalInFocusArea provides false) {
            FocusFrame { content(root) }
        }
    }
}

/**
 * What the app's windows give their content for the keyboard: the first key lands on what a page is for, Page Up, Page
 * Down, Home and End move through its list, the arrows go to the neighbour in their direction, and Tab passes a list's
 * titles in one press.
 */
@Composable
fun KeyboardFocusHost(content: @Composable () -> Unit) {
    FocusRootScope(overlay = false) { content() }
}

/**
 * Where the keyboard is in the app's window, or in one overlay over it, such as a sheet or a menu, and what the keys
 * that move it do. Compose moves focus to the neighbour in a direction inside a list; this adds where the arrows go
 * from there, where the first key lands, the keys that move a screen at a time, and putting focus back on the control
 * an overlay was opened from. In a window with shortcuts, one of those may be on an arrow, so the arrows come through
 * its [KeyboardShortcutRegistry]; elsewhere the root takes them itself ([ownArrows]).
 */
internal class FocusRoot(
    private val focusManager: FocusManager,
    private val inputModes: InputModeManager,
    private val scope: CoroutineScope,
    overlay: Boolean,
    private val closed: Boolean,
    private val ownArrows: Boolean,
) {
    private val areas = mutableListOf<FocusAreaState>()
    private val places = linkedSetOf<FocusPlaceNode>()
    private val requester = FocusRequester()

    var hasFocus by mutableStateOf(false)
        private set

    private val overlays = mutableStateListOf<FocusRoot>()

    /** Whether an overlay has the keyboard instead. */
    val isCovered: Boolean get() = overlays.isNotEmpty()

    private var coordinates: LayoutCoordinates? = null

    // The title or row last clicked, which the next key goes on from
    private var clicked: FocusPlaceNode? = null

    // On the desktop a click also puts focus on a button of the sidebar or of a bar. Null once a key moved on from there.
    private var clickedAt: Offset? = null

    // The list or page come back to, which the keyboard goes on in where it was
    private var returnedTo: FocusAreaState? = null

    // Tab past the last control clears focus and enters the window again at its first one, which isn't a first key
    private var justLeft = false

    // Android puts focus back at once when what had it goes, on a page that is still to show what it is for
    private val lostWithItsPage: Boolean get() = justLeft && current == null

    // Android would put focus on the window's first control as it is taken off
    private var leaving = false

    // Until an overlay has found where the keyboard goes in it. Android would put it on the first control in view
    private var opening = overlay

    /** Goes back as Android's Back does; null where Escape does by itself. Returns false with nothing to go back to. */
    var goBack: (() -> Boolean)? = null

    // What an overlay drawn in this window was opened from, which gets focus back as that goes. Android would put it on
    // the window's first control before then.
    private var awaitsReturn: FocusPlaceNode? = null

    /** The control focus is on, or was last on while it is elsewhere, such as in an overlay. */
    var current: FocusPlaceNode? = null
        private set

    val modifier: Modifier = Modifier
        .focusRequester(requester)
        .onFocusChanged(::onFocusChanged)
        .focusProperties {
            onEnter = {
                val byItself = requestedFocusDirection in KeyDirections &&
                    (leaving || opening || lostWithItsPage || (justLeft && awaitsReturn != null))
                if (byItself) {
                    cancelFocusChange()
                } else {
                    onEnter(requestedFocusDirection)
                }
            }
            onExit = {
                if (closed && requestedFocusDirection in KeyDirections) cancelFocusChange()
            }
        }
        .onKeyEvent(::onKeyLeft)
        .onPlaced { coordinates = it }
        .focusGroup()

    /** Follows the presses anywhere in the window or overlay, whatever they are for. */
    val pressObserver: Modifier = Modifier.pointerInput(this) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) onPress(event.changes.first().position)
            }
        }
    }

    /** The first key into the window lands on what its page is for rather than on the control nearest a corner. */
    private fun onEnter(direction: FocusDirection) {
        val panel = overlays.lastOrNull { it.closed }
        if (panel != null && direction in KeyDirections && panel.focusStart()) return
        if (direction in KeyDirections && !justLeft) {
            val _ = focusStart() || focusFirstOnPage()
        }
    }

    private fun onFocusChanged(state: FocusState) {
        if (hasFocus && !state.hasFocus) {
            justLeft = true
            scope.launch {
                withFrameNanos {}
                val wentWithItsPage = lostWithItsPage
                justLeft = false
                if (wentWithItsPage) goOnWhereLeft()
            }
        }
        hasFocus = state.hasFocus
    }

    /** Puts focus back where it was on a page come back to, once nothing on the page left has it any more. */
    private suspend fun goOnWhereLeft() {
        // The page's titles may be there only some frames after the page
        repeat(MOST_FRAMES_TO_TITLES) {
            withFrameNanos {}
            val area = returnedTo ?: return
            if (hasFocus || isCovered || inputModes.inputMode != InputMode.Keyboard) return
            if (area.focusLast()) return
        }
    }

    /** The keyboard doesn't stay behind on a control the pointer has left for another. */
    private fun onPress(position: Offset) {
        val inWindow = coordinates?.takeIf { it.isAttached }?.localToWindow(position) ?: return
        areas.forEach { it.forgetLast() }
        returnedTo = null
        clickedAt = inWindow
        clicked = places.lastOrNull { it.outerArea()?.isPageContent == true && inWindow in it.bounds() }
        val from = current?.takeIf { it.hasFocus && it.kind != FocusPlaceKind.Field } ?: return
        // A click on the control itself focuses it anew, and one that loses and regains focus at once keeps its frame
        // after it has lost it for good
        if (inWindow !in from.bounds()) focusManager.clearFocus()
    }

    /** A key nothing in here took. */
    private fun onKeyLeft(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        val press = event.toKeyPress()
        val back = goBack
        return when {
            // Compose on Android would only move focus out, from a button to the row it is in
            press == EscapePress && back != null -> {
                val _ = back()
                true
            }
            closed && press.key == Key.Tab -> {
                onKeyboardUsed()
                val direction = if (press.shift) FocusDirection.Previous else FocusDirection.Next
                focusManager.moveFocus(direction) || requester.requestEndFocus(direction)
            }
            press.focusMove() is FocusMove.Page -> onKey(press)
            // The platform would look for a neighbour itself where there is none
            ownArrows && press.focusMove() != null -> onKey(press) || hasFocus
            else -> false
        }
    }

    /** Shows the frame, and lets buttons and rows take focus, which they can't in a window last worked by touch. */
    fun onKeyboardUsed() {
        val _ = inputModes.requestInputMode(InputMode.Keyboard)
    }

    /** Runs a key no control took. Returns false when it moves nothing. */
    fun onKey(press: KeyPress): Boolean {
        val move = press.focusMove() ?: return false
        onKeyboardUsed()
        return when (move) {
            is FocusMove.Neighbour -> toNeighbour(move.direction) || nudge(move.direction)
            is FocusMove.Page -> pagedArea()?.page(move) ?: false
        }
    }

    private fun toNeighbour(direction: FocusDirection): Boolean {
        val from = current?.takeIf { it.isAttached && it.hasFocus } ?: return focusManager.moveFocus(direction)
        val fromClick = clickedAt?.let { it in from.bounds() } ?: false
        clickedAt = null
        // The first arrow after a click on the way to a page is for the page
        if (fromClick && from.kind != FocusPlaceKind.Field && from.outerArea()?.isPageContent != true && focusStart()) {
            return true
        }
        if (places.neighbourInRow(from, direction)?.requestFocus() == true) return true
        val page = from.outerArea()
        val beside = places.neighbours(from, page, direction)
        // Compose would go on to something over or under it. A shelf may have more to come than is there yet.
        if (page != null && from.area === page && !places.hasLevel(from, page, direction)) {
            return beside.any { it.requestFocus() }
        }
        if (page != null) {
            page.held = true
            val moved = moveToControl(direction)
            page.held = false
            if (moved) return true
        }
        return beside.any { it.requestFocus() }
    }

    /** Moves on past what only takes focus to have its text copied, such as a description, and would show no frame. */
    fun moveToControl(direction: FocusDirection): Boolean {
        var moved = focusManager.moveFocus(direction)
        var passed = 0
        while (moved && current?.hasFocus != true && passed++ < MOST_TEXTS_PASSED) {
            moved = focusManager.moveFocus(direction)
        }
        return moved
    }

    /** Scrolls on towards what has nothing to put focus on, such as a long description under the last button. */
    private fun nudge(direction: FocusDirection): Boolean {
        val page = pagedArea()?.takeIf { current?.outerArea()?.isBesidePage != true } ?: return false
        return when (direction) {
            FocusDirection.Up -> page.nudge(forward = false)
            FocusDirection.Down -> page.nudge(forward = true)
            else -> false
        }
    }

    private fun pagedArea(): FocusAreaState? = areas.lastOrNull { it.hasFocus && it.isPageContent } ?: startArea()

    /**
     * Puts focus on what was last clicked or where it last was, on a page come back to; otherwise on what the page is
     * for, or on the first title in view of its first list.
     */
    fun focusStart(): Boolean = clicked?.requestFocus() ?: false ||
        areas.any { it.isPageContent && it.focusLast() } ||
        focusFound()

    /** Puts focus on what the page is for, or on the first title in view, such as after a search. */
    fun focusFound(): Boolean {
        return focusOffer() || focusMain() || focusList()
    }

    /** Puts focus on an offer over the page; false where there is none. */
    fun focusOffer(): Boolean = focusShown(FocusPlaceKind.Offer)

    /** Puts focus on what the page is for; false where nothing says it is. */
    fun focusMain(): Boolean = focusShown(FocusPlaceKind.Main)

    private fun focusShown(kind: FocusPlaceKind): Boolean {
        onKeyboardUsed()
        return lastShown(kind)?.requestFocus() ?: false
    }

    private fun lastShown(kind: FocusPlaceKind): FocusPlaceNode? =
        places.lastOrNull { it.kind == kind && !it.bounds().isEmpty }

    /** Puts focus on the topmost control of a page that has no list, rather than on the sidebar beside it. */
    fun focusFirstOnPage(): Boolean = places
        .filter { it.kind != FocusPlaceKind.Field && it.outerArea()?.isBesidePage != true && !it.bounds().isEmpty }
        .minWithOrNull(compareBy({ it.bounds().top }, { it.bounds().left }))
        ?.requestFocus() ?: false

    /** Puts focus on the first title or row in view. */
    fun focusList(): Boolean {
        onKeyboardUsed()
        return startArea()?.focusStart() ?: false
    }

    // Of what is side by side, a list of titles, such as the chapters beside what a series is about, and otherwise the
    // first, such as a settings page's groups. A pager's other pages are out of view.
    private fun startArea(): FocusAreaState? = areas
        .filter { it.isPageContent && !it.bounds.isEmpty }
        .minWithOrNull(compareBy({ !it.hasTitles() }, { it.bounds.left }, { it.bounds.top }))

    /** Takes focus off everything, for what the keys do without it. */
    fun leave() {
        // Nothing opened from here on was opened from it, to give focus back to
        current = null
        leaving = true
        focusManager.clearFocus()
        scope.launch {
            withFrameNanos {}
            leaving = false
        }
    }

    // The control focus was on went, with nothing else focused since
    private var lostControl = false

    /** Whether the keyboard has nothing to go on from, as the control focus was on went. */
    val hasLostControl: Boolean
        get() = lostControl && !hasFocus && !isCovered && inputModes.inputMode == InputMode.Keyboard

    /** Moves the keyboard into an overlay that opened while it was in use, unless a field there took focus already. */
    suspend fun takeKeyboard() {
        if (inputModes.inputMode != InputMode.Keyboard) {
            opening = false
            return
        }
        // Focus only goes to a control that has been placed
        withFrameNanos {}
        withFrameNanos {}
        var frames = 0
        // What a sheet is for, such as the chapter being read in a list of them, may be the last of it to slide in
        while (
            places.any { it.kind == FocusPlaceKind.Main } &&
            lastShown(FocusPlaceKind.Main) == null &&
            frames++ < MOST_FRAMES_TO_OPEN
        ) {
            withFrameNanos {}
        }
        opening = false
        if (!hasFocus && !focusStart()) requester.requestFocus()
    }

    fun onOverlayOpened(overlay: FocusRoot, opener: FocusPlaceNode?) {
        overlays += overlay
        if (overlay.closed) awaitsReturn = opener
        // A panel opened with the pointer leaves a viewer its keys, but the next Tab goes into it, not on behind it
        if (overlay.closed && inputModes.inputMode != InputMode.Keyboard) focusManager.clearFocus()
    }

    fun onOverlayClosed(overlay: FocusRoot) {
        overlays -= overlay
    }

    /** Gives focus back to [place], which an overlay was opened from, unless something here has it already. */
    fun giveBack(place: FocusPlaceNode) {
        scope.launch {
            // The overlay's window still has the keyboard as its content goes
            withFrameNanos {}
            awaitsReturn = null
            if (!hasFocus && place.isAttached) place.requestFocus()
        }
    }

    fun onFocused(place: FocusPlaceNode) {
        // The control it marks tells itself
        if (place.kind.marksControl) return
        current = place
        lostControl = false
        returnedTo = null
        val area = place.outerArea()?.takeIf { it.isPageContent } ?: return
        areas.forEach { if (it !== area) it.forgetLast() }
        area.onFocused(place)
    }

    fun placeAttached(place: FocusPlaceNode) {
        places += place
    }

    fun placeDetached(place: FocusPlaceNode) {
        places -= place
        if (clicked === place) clicked = null
        if (current === place) {
            current = null
            lostControl = true
        }
    }

    fun add(area: FocusAreaState) {
        areas += area
        if (area.isPageContent && area.last != null) {
            returnedTo = area
            scope.launch { goOnWhereLeft() }
        }
    }

    fun remove(area: FocusAreaState) {
        areas -= area
        if (returnedTo === area) returnedTo = null
    }
}

/** What a key does to focus. */
internal sealed interface FocusMove {
    data class Neighbour(val direction: FocusDirection) : FocusMove

    enum class Page : FocusMove { Up, Down, First, Last }
}

internal fun KeyPress.focusMove(): FocusMove? {
    if (ctrl || alt || shift || meta) return null
    return when (key) {
        Key.DirectionUp -> FocusMove.Neighbour(FocusDirection.Up)
        Key.DirectionDown -> FocusMove.Neighbour(FocusDirection.Down)
        Key.DirectionLeft -> FocusMove.Neighbour(FocusDirection.Left)
        Key.DirectionRight -> FocusMove.Neighbour(FocusDirection.Right)
        Key.PageUp -> FocusMove.Page.Up
        Key.PageDown -> FocusMove.Page.Down
        Key.MoveHome -> FocusMove.Page.First
        Key.MoveEnd -> FocusMove.Page.Last
        else -> null
    }
}

/** Puts focus on the first control of a group, or for [FocusDirection.Previous] on its last, to go round in it. */
internal fun FocusRequester.requestEndFocus(direction: FocusDirection): Boolean =
    // Up is what enters a group at its last control
    requestFocus(if (direction == FocusDirection.Previous) FocusDirection.Up else FocusDirection.Enter)

internal val EscapePress = KeyPress(Key.Escape)

private const val MOST_TEXTS_PASSED = 4
private const val MOST_FRAMES_TO_TITLES = 30
private const val MOST_FRAMES_TO_OPEN = 30

private val KeyDirections = setOf(
    FocusDirection.Next,
    FocusDirection.Previous,
    FocusDirection.Up,
    FocusDirection.Down,
    FocusDirection.Left,
    FocusDirection.Right,
)

/**
 * Whether the window lies over another view that takes the presses its own controls don't, as the manga reader's bars
 * lie over its pages on Android. A window that follows every press would keep them all from that view.
 */
val LocalPressesPassThrough = staticCompositionLocalOf { false }

/** Null outside the app's window, such as in a preview. */
internal val LocalFocusRoot = staticCompositionLocalOf<FocusRoot?> { null }
