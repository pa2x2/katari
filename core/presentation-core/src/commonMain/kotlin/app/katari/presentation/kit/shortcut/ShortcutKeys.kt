package app.katari.presentation.kit.shortcut

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** One way to trigger a [KeyboardShortcut]. */
sealed interface ShortcutKeys {
    /** [key] pressed with exactly the modifiers set here. [keyName] is the key's label as the list shows it. */
    data class Chord(
        val key: Key,
        val keyName: String,
        val ctrl: Boolean = false,
        val alt: Boolean = false,
        val shift: Boolean = false,
    ) : ShortcutKeys {
        internal fun matches(press: KeyPress): Boolean = press == this.press

        /** The press that triggers it, whatever the list names its key. */
        internal val press: KeyPress
            get() = KeyPress(key = key, ctrl = ctrl, alt = alt, shift = shift)

        companion object {
            /**
             * [key] with these modifiers, named the way the list names keys, for keys a screen takes from a table of
             * its own, such as the readers'.
             */
            @Composable
            fun of(key: Key, ctrl: Boolean = false, alt: Boolean = false, shift: Boolean = false): Chord =
                Chord(key, keyName(key, shift), ctrl = ctrl, alt = alt, shift = shift)
        }
    }

    /** The mouse's back button. The window watches the pointer for it, so it is listed but never matched to a key. */
    data object MouseBack : ShortcutKeys
}

/** A key going down and the modifiers held with it. */
internal data class KeyPress(
    val key: Key,
    val ctrl: Boolean = false,
    val alt: Boolean = false,
    val shift: Boolean = false,
    val meta: Boolean = false,
)

internal fun KeyEvent.toKeyPress() = KeyPress(
    key = key,
    ctrl = isCtrlPressed,
    alt = isAltPressed,
    shift = isShiftPressed,
    meta = isMetaPressed,
)

@Composable
private fun keyName(key: Key, shift: Boolean): String = when (key) {
    Key.DirectionRight -> "→"
    Key.DirectionLeft -> "←"
    Key.DirectionDown -> "↓"
    Key.DirectionUp -> "↑"
    Key.PageDown -> stringResource(MR.strings.key_page_down)
    Key.PageUp -> stringResource(MR.strings.key_page_up)
    Key.MoveHome -> stringResource(MR.strings.key_home)
    Key.MoveEnd -> stringResource(MR.strings.key_end)
    ContextMenuKey -> stringResource(MR.strings.key_menu)
    Key.Equals -> if (shift) "+" else "="
    Key.NumPadAdd -> "+"
    Key.Minus, Key.NumPadSubtract -> "−"
    Key.Zero, Key.NumPad0 -> "0"
    Key.F3 -> "F3"
    Key.F -> "F"
    Key.N -> "N"
    Key.P -> "P"
    else -> error("No name for $key")
}
