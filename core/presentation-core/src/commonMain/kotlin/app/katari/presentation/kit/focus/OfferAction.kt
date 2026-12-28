package app.katari.presentation.kit.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.LocalKeyboardShortcuts
import app.katari.presentation.kit.shortcut.ScreenShortcuts

/**
 * The button after it is what an offer over the page is for, such as Undo in the player's note that it skipped an
 * intro, or the way past a problem in the page, such as Retry on a chapter that failed to load. While it is in view,
 * Enter runs [onTake] ([ScreenShortcuts.takeOffer]), listed as [label], and the first key that moves focus lands on it
 * ahead of what the page is for ([firstKeyLandsHere]).
 */
@Composable
fun Modifier.takesOffer(label: String, onTake: () -> Unit): Modifier {
    val place = focusPlace(FocusPlaceKind.Offer)
    if (LocalKeyboardShortcuts.current == null) return place
    // A reader keeps the pages beside the one shown composed, with what they offer
    var inView by remember { mutableStateOf(false) }
    KeyboardShortcutHandler(ScreenShortcuts.takeOffer(label), enabled = inView, onTrigger = onTake)
    return place.onVisibilityChanged(minFractionVisible = 0f) { inView = it }
}
