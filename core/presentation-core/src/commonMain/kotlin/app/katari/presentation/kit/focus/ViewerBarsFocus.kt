package app.katari.presentation.kit.focus

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.katari.presentation.kit.shortcut.KeyPress
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.ShortcutGroup
import app.katari.presentation.kit.shortcut.ShortcutKeys
import app.katari.presentation.kit.shortcut.toKeyPress
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The keyboard on bars that show over something watched or read only now and then, such as the player's controls or a
 * reader's bars. Tab brings them up through a [ViewerBarsTabStop] or [tabLeadsToBars], with the frame on the control
 * marked with [firstKeyLandsHere]. Whoever hides them after a while, or as a page turns, leaves them up while [held];
 * Escape puts them away. With a remote, which has no Tab, OK does what Tab does until something is framed, and then the
 * arrows go through the bars rather than on through the content ([arrowsLeaveContent]).
 */
@Stable
class ViewerBarsFocus internal constructor(
    private val root: FocusRoot?,
    private val inputModes: InputModeManager,
    private val byRemote: Boolean,
) {
    internal var visible by mutableStateOf(false)
    internal var hasFocus by mutableStateOf(false)
    internal var released by mutableStateOf(false)

    /** Tab brought the bars up, and the frame goes to them once they are there. */
    internal var arriving by mutableStateOf(false)

    /**
     * The content went on from a control framed in it, such as Retry as its page turns, until the next arrow. Android puts
     * the focus on the next thing in the window then, which must not be the [ViewerBarsTabStop].
     */
    var passing by mutableStateOf(false)

    /** The keyboard brought the bars up or went to them, and it goes back to them or puts them away. */
    internal var taken by mutableStateOf(false)

    internal val requester = FocusRequester()

    /** Whether Tab goes from the content to the bars or an offer, rather than on from a control framed in the content. */
    internal val takeTab: Boolean get() = root?.current?.hasFocus != true

    /** Whether the frame is on a control over the content, or a panel or sheet has the keys. */
    val hasKeys: Boolean get() = !takeTab || root?.isCovered == true

    /**
     * Whether a remote's arrows are for the bars, as those are [held], or for a panel over the content. A keyboard's go
     * on through the content, as it has Tab for the bars.
     */
    val arrowsLeaveContent: Boolean get() = byRemote && (held || root?.isCovered == true)

    private var okPressed = false

    /**
     * Whether [event] is the content's OK on a remote, which runs [onOk] as it is let go. Another key's is false, and
     * OK's while [hasKeys], as it then presses what is framed.
     */
    fun takeOk(event: KeyEvent, onOk: () -> Unit = ::goToOfferOrBars): Boolean {
        if (!byRemote || event.key !in OkKeys) return false
        if (event.type == KeyEventType.KeyDown) {
            okPressed = !hasKeys
            return okPressed
        }
        // One pressed elsewhere, such as on the chapter that opened the reader, is let go here
        if (!okPressed) return false
        okPressed = false
        onOk()
        return true
    }

    /** Puts the frame on an offer over the content ([takesOffer]), or else brings the bars up with it on them. */
    fun goToOfferOrBars() {
        if (root?.focusOffer() != true) arriving = true
    }

    /**
     * Puts the frame on an offer the content stopped for, such as Play now at an episode's end, once it is in view. For
     * where one key both works the content and presses, so nobody finds that out by pressing it.
     */
    suspend fun goToOffer() {
        repeat(MOST_FRAMES_TO_BARS) {
            withFrameNanos {}
            if (root?.focusOffer() == true) {
                release()
                return
            }
        }
    }

    private val byKeyboard: Boolean get() = !released && inputModes.inputMode == InputMode.Keyboard

    /** Whether the frame is on one of the bars' controls, so they stay. */
    val held: Boolean get() = hasFocus && byKeyboard

    /** Whether Escape puts the bars away before it does anything else. */
    internal val takeEscape: Boolean get() = visible && taken && byKeyboard

    /**
     * Lets the bars go, though something in them is focused, until Tab next moves the frame: the person took up the
     * mouse, or a button that takes focus as it shows was not one they went to.
     */
    fun release() {
        released = true
    }

    /** Takes the frame off a button that took it as it showed, unless the person has gone to a control since. */
    fun takeBack() {
        if (hasFocus && !held) root?.leave()
    }
}

/**
 * The [ViewerBarsFocus] of bars that are [visible] now, and that [onShow] and [onHide] bring up and put away.
 * [tabLabel] says in the list of shortcuts what Tab does here.
 */
@Composable
fun rememberViewerBarsFocus(
    visible: Boolean,
    tabLabel: String,
    onShow: () -> Unit,
    onHide: () -> Unit,
): ViewerBarsFocus {
    val root = LocalFocusRoot.current
    val inputModes = LocalInputModeManager.current
    val byRemote = workedByRemote()
    val bars = remember(root, inputModes, byRemote) { ViewerBarsFocus(root, inputModes, byRemote) }
    val show by rememberUpdatedState(onShow)
    SideEffect { bars.visible = visible }
    LaunchedEffect(bars.held) {
        if (!bars.held) return@LaunchedEffect
        bars.taken = true
        if (!bars.visible) show()
    }
    LaunchedEffect(visible) {
        // A reader's settings put them away for a look at the page, and the frame goes back to them after
        if (visible || root?.isCovered == true) return@LaunchedEffect
        // Put away by other means than Escape, such as the menu key, they'd keep the keys while they slide out
        if (bars.held) root?.leave()
        bars.taken = false
    }
    LaunchedEffect(bars) {
        var framed = false
        snapshotFlow { bars.hasFocus to (root?.isCovered == true) }.collect { (hasFocus, covered) ->
            when {
                hasFocus -> framed = true
                framed && !covered -> {
                    framed = false
                    // An overlay gives focus back a frame after it closed
                    repeat(2) { withFrameNanos {} }
                    // The framed control went, such as a slider as a chapter of a single page comes up
                    if (bars.taken && !bars.released && root?.hasLostControl == true) bars.arriving = true
                }
            }
        }
    }
    LaunchedEffect(bars.arriving) {
        if (!bars.arriving) return@LaunchedEffect
        show()
        for (frame in 1..MOST_FRAMES_TO_BARS) {
            withFrameNanos {}
            if (root?.focusMain() == true) break
            if (frame == MOST_FRAMES_TO_BARS && root?.focusFirstOnPage() != true) root?.leave()
        }
        bars.arriving = false
    }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = bars.takeEscape,
        onBackCompleted = {
            onHide()
            root?.leave()
        },
    )
    ViewerBarsShortcuts(tabLabel)
    return bars
}

/**
 * Where Tab goes from what is watched or read while its [bars] are hidden, which brings them up. Place it after the
 * content, so Tab reaches what is in that first, such as Retry on a page that failed to load. Without [enabled], as
 * where the bars can't show, Tab passes it.
 */
@Composable
fun ViewerBarsTabStop(bars: ViewerBarsFocus, enabled: Boolean = true) {
    Box(
        Modifier
            .requiredSize(0.dp)
            .onFocusChanged { if (it.isFocused) bars.arriving = true }
            .focusProperties { canFocus = bars.arriving || (enabled && !bars.visible && !bars.passing) }
            .focusTarget(),
    )
}

/**
 * For content that has the keys itself, such as a book's page: Tab, or OK on a remote, goes from it to an offer over the page
 * ([takesOffer]) or else to the [bars], and round in those rather than on into the page's text and links, where
 * no frame shows and the page would scroll along.
 */
fun Modifier.tabLeadsToBars(bars: ViewerBarsFocus): Modifier = this
    .onKeyEvent { event ->
        val leads = event.toKeyPress() == TabPress && bars.takeTab
        if (leads && event.type == KeyEventType.KeyDown) bars.goToOfferOrBars()
        leads || bars.takeOk(event)
    }
    .focusProperties {
        onEnter = {
            if (requestedFocusDirection == FocusDirection.Next || requestedFocusDirection == FocusDirection.Previous) {
                val round = bars.visible && bars.requester.requestEndFocus(requestedFocusDirection)
                if (!round) {
                    bars.goToOfferOrBars()
                    cancelFocusChange()
                }
            }
        }
    }
    .focusGroup()

/** Marks what [bars] are made of: while the frame is on a control in it, they show and stay ([ViewerBarsFocus.held]). */
fun Modifier.viewerBars(bars: ViewerBarsFocus): Modifier = this
    .focusRequester(bars.requester)
    .onFocusChanged {
        bars.hasFocus = it.hasFocus
        bars.released = false
    }
    .onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.Tab) bars.released = false
        false
    }
    .focusGroup()

/** For the list of shortcuts only: Tab and Enter reach the focused control by themselves. */
@Composable
private fun ViewerBarsShortcuts(tabLabel: String) {
    KeyboardShortcutHandler(
        KeyboardShortcut(
            id = "viewerBars.show",
            label = tabLabel,
            keys = listOf(ShortcutKeys.Chord(Key.Tab, stringResource(MR.strings.key_tab))),
            group = ShortcutGroup.CurrentScreen,
            whileTyping = false,
        ),
    ) {}
    KeyboardShortcutHandler(
        KeyboardShortcut(
            id = "viewerBars.press",
            label = stringResource(MR.strings.keyboard_shortcut_press_framed),
            keys = listOf(ShortcutKeys.Chord(Key.Enter, stringResource(MR.strings.key_enter))),
            group = ShortcutGroup.CurrentScreen,
            whileTyping = false,
        ),
    ) {}
}

private val TabPress = KeyPress(Key.Tab)

private val OkKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

// Bars that slide in from the edge are in view only some frames after they are shown
private const val MOST_FRAMES_TO_BARS = 10
