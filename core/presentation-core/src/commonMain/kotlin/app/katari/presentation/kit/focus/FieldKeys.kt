package app.katari.presentation.kit.focus

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import app.katari.presentation.kit.shortcut.toKeyPress

/**
 * Up and Down leave the search field after this, which has a single line. Down goes to what it found, as the first key on
 * a page does, or right under a field that is in the list itself.
 */
@Composable
internal fun Modifier.upAndDownLeave(): Modifier {
    val root = LocalFocusRoot.current ?: return this
    val inList = LocalInFocusArea.current
    return onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val press = event.toKeyPress()
        when (press.focusMove()) {
            FocusMove.Neighbour(FocusDirection.Up) -> root.onKey(press)
            FocusMove.Neighbour(FocusDirection.Down) -> (!inList && root.focusFound()) || root.onKey(press)
            else -> false
        }
    }
}

/**
 * Leaves the slider after this only the left and right arrows: it would take every key that moves focus, so the keyboard
 * couldn't go past it and Page Down over a page of settings would change one.
 */
@Composable
internal fun Modifier.onlySidewaysKeys(): Modifier {
    val root = LocalFocusRoot.current ?: return this
    return onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val press = event.toKeyPress()
        press.key != Key.DirectionLeft && press.key != Key.DirectionRight && root.onKey(press)
    }
}
