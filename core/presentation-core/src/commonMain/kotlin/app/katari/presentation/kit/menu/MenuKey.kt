package app.katari.presentation.kit.menu

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import app.katari.presentation.kit.shortcut.ContextMenuKey
import app.katari.presentation.kit.shortcut.KeyPress
import app.katari.presentation.kit.shortcut.toKeyPress

/**
 * Runs [onOpen] on the menu key or Shift+F10 with focus on what this is around, which open what a right-click there
 * does. Of several around the focused control, the innermost gets the key.
 */
internal fun Modifier.menuKey(enabled: Boolean = true, onOpen: () -> Unit): Modifier =
    if (!enabled) {
        this
    } else {
        onKeyEvent { event ->
            val opens = event.type == KeyEventType.KeyDown && event.toKeyPress() in MenuKeys
            if (opens) onOpen()
            opens
        }
    }

private val MenuKeys = setOf(KeyPress(ContextMenuKey), KeyPress(Key.F10, shift = true))
