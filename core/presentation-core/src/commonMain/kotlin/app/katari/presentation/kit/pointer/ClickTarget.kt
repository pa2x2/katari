package app.katari.presentation.kit.pointer

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import app.katari.presentation.kit.focus.FocusPlaceKind
import app.katari.presentation.kit.focus.focusPlace

/**
 * Goes before what makes a row, tile, card or picture act on a click: the hand cursor over it, in a window worked with a
 * mouse, and a place the keyboard can be put on, which [place] tells apart from others.
 */
@Composable
internal fun Modifier.clickTarget(
    enabled: Boolean = true,
    place: FocusPlaceKind = FocusPlaceKind.Control,
): Modifier {
    if (!enabled) return this
    val cursor = if (LocalWindowHasMouse.current) pointerHoverIcon(PointerIcon.Hand) else this
    return cursor.focusPlace(place)
}
