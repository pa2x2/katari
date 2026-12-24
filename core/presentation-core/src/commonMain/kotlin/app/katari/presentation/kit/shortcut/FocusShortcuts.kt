package app.katari.presentation.kit.shortcut

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What the keys that move focus do, for the list of shortcuts only: the focused control and
 * [app.katari.presentation.kit.focus.FocusRoot] act on them. Those whose keys the screen has for something else, such as
 * a reader's arrows, are left out ([listed]).
 */
@Composable
internal fun focusShortcuts(listed: List<KeyboardShortcut>): List<KeyboardShortcut> {
    val taken = listed.flatMap { it.keys }.filterIsInstance<ShortcutKeys.Chord>().map { it.press }
    return allFocusShortcuts().filter { shortcut ->
        shortcut.keys.none { it is ShortcutKeys.Chord && it.press in taken }
    }
}

@Composable
private fun allFocusShortcuts() = listOf(
    focusShortcut(
        id = "navigation.move",
        label = stringResource(MR.strings.keyboard_shortcut_move),
        ShortcutKeys.Chord.of(Key.DirectionUp),
        ShortcutKeys.Chord.of(Key.DirectionDown),
        ShortcutKeys.Chord.of(Key.DirectionLeft),
        ShortcutKeys.Chord.of(Key.DirectionRight),
    ),
    focusShortcut(
        id = "navigation.movePart",
        label = stringResource(MR.strings.keyboard_shortcut_move_part),
        ShortcutKeys.Chord(Key.Tab, stringResource(MR.strings.key_tab)),
    ),
    focusShortcut(
        id = "navigation.moveScreen",
        label = stringResource(MR.strings.keyboard_shortcut_move_screen),
        ShortcutKeys.Chord.of(Key.PageUp),
        ShortcutKeys.Chord.of(Key.PageDown),
    ),
    focusShortcut(
        id = "navigation.moveEnd",
        label = stringResource(MR.strings.keyboard_shortcut_move_end),
        ShortcutKeys.Chord.of(Key.MoveHome),
        ShortcutKeys.Chord.of(Key.MoveEnd),
    ),
    // Ctrl+Enter opens it the same way, since clicks from the keyboard ignore modifiers, and is left out until something
    // opens in a window of its own
    focusShortcut(
        id = "navigation.open",
        label = stringResource(MR.strings.keyboard_shortcut_open_focused),
        ShortcutKeys.Chord(Key.Enter, stringResource(MR.strings.key_enter)),
    ),
    focusShortcut(
        id = "navigation.openMenu",
        label = stringResource(MR.strings.keyboard_shortcut_open_menu),
        ShortcutKeys.Chord.of(ContextMenuKey),
        ShortcutKeys.Chord(Key.F10, "F10", shift = true),
    ),
)

private fun focusShortcut(id: String, label: String, vararg keys: ShortcutKeys) =
    KeyboardShortcut(id = id, label = label, keys = keys.asList(), group = ShortcutGroup.Navigation)
