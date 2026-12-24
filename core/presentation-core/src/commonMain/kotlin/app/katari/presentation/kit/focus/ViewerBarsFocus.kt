package app.katari.presentation.kit.focus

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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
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
 * Escape puts them away.
 */
@Stable
class ViewerBarsFocus internal constructor(
    private val root: FocusRoot?,
    private val inputModes: InputModeManager,
) {
    internal var visible by mutableStateOf(false)
    internal var hasFocus by mutableStateOf(false)
    internal var released by mutableStateOf(false)

    /** Tab brought the bars up, and the frame goes to them once they are there. */
    internal var arriving by mutableStateOf(false)

    /** Whether Tab goes from the content to the bars or an offer, rather than on from a control framed in the content. */
    internal val takeTab: Boolean get() = !visible && root?.current?.hasFocus != true

    internal fun goToOfferOrBars() {
        if (root?.focusOffer() != true) arriving = true
    }

    /** Whether the frame is on one of the bars' controls, so they stay. */
    val held: Boolean get() = hasFocus && !released && inputModes.inputMode == InputMode.Keyboard

    /**
     * Lets the bars go, though something in them is focused, until Tab next moves the frame: the person took up the
     * mouse, or a button that takes focus as it shows was not one they went to.
     */
    fun release() {
        released = true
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
    val bars = remember(root, inputModes) { ViewerBarsFocus(root, inputModes) }
    val show by rememberUpdatedState(onShow)
    SideEffect { bars.visible = visible }
    LaunchedEffect(bars.held) {
        if (bars.held && !bars.visible) show()
    }
    LaunchedEffect(visible) {
        // Put away by other means than Escape, such as the menu key, they'd keep the keys while they slide out
        if (!visible && bars.held) root?.leave()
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
                    if (bars.visible && !bars.released && root?.hasLostControl == true) bars.arriving = true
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
        isBackEnabled = visible && bars.held,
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
            .focusProperties { canFocus = bars.arriving || (enabled && !bars.visible) }
            .focusTarget(),
    )
}

/**
 * For content that has the keys itself while its [bars] are hidden, such as a book's page: Tab goes from it to an offer
 * over the page ([firstKeyTakesOffer]) or else brings the bars up, rather than first through the page's text and links.
 * Those are where Tab goes while the bars are up.
 */
fun Modifier.tabLeadsToBars(bars: ViewerBarsFocus): Modifier = onKeyEvent { event ->
    val leads = event.toKeyPress() == TabPress && bars.takeTab
    if (leads && event.type == KeyEventType.KeyDown) bars.goToOfferOrBars()
    leads
}

/** Marks what [bars] are made of: while the frame is on a control in it, they show and stay ([ViewerBarsFocus.held]). */
fun Modifier.viewerBars(bars: ViewerBarsFocus): Modifier = this
    .onFocusChanged {
        bars.hasFocus = it.hasFocus
        bars.released = false
    }
    .onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.Tab) bars.released = false
        false
    }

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

// Bars that slide in from the edge are in view only some frames after they are shown
private const val MOST_FRAMES_TO_BARS = 10
