package eu.kanade.presentation.more.stats.recap.story

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.ShortcutGroup
import app.katari.presentation.kit.shortcut.ShortcutKeys
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The arrow keys turn a recap's pages, each to the side it points at, and Space pauses it, where the window has keyboard shortcuts. As in the player they take
 * the keys before a focused control, so Space never presses the focused button; Tab still moves between the buttons.
 */
@Composable
internal fun RecapStoryKeys(
    canGoBack: Boolean,
    canGoForward: Boolean,
    onTurn: (by: Int) -> Unit,
    onPlayPause: () -> Unit,
) {
    val isRightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    KeyboardShortcutHandler(
        shortcut = recapShortcut(
            id = "recap.previous",
            label = stringResource(MR.strings.action_previous_page),
            key = ShortcutKeys.Chord.of(if (isRightToLeft) Key.DirectionRight else Key.DirectionLeft),
        ),
        enabled = canGoBack,
    ) { onTurn(-1) }
    KeyboardShortcutHandler(
        shortcut = recapShortcut(
            id = "recap.next",
            label = stringResource(MR.strings.action_next_page),
            key = ShortcutKeys.Chord.of(if (isRightToLeft) Key.DirectionLeft else Key.DirectionRight),
        ),
        enabled = canGoForward,
    ) { onTurn(1) }
    KeyboardShortcutHandler(shortcut = recapPlayPauseShortcut(), enabled = canGoForward, onTrigger = onPlayPause)
}

@Composable
internal fun recapPlayPauseShortcut() = recapShortcut(
    id = "recap.playPause",
    label = stringResource(MR.strings.shortcut_play_pause),
    key = ShortcutKeys.Chord(Key.Spacebar, stringResource(MR.strings.key_space)),
)

private fun recapShortcut(id: String, label: String, key: ShortcutKeys) = KeyboardShortcut(
    id = id,
    label = label,
    keys = listOf(key),
    group = ShortcutGroup.CurrentScreen,
    whileTyping = false,
    beforeFocus = true,
)
