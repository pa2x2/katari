package app.katari.presentation.kit.field

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.flow.collectLatest

/**
 * Focuses a text field as it first shows, which raises the soft keyboard, such as the first field of a sign-in screen.
 * Not when [show] is false.
 */
@Composable
fun Modifier.showSoftKeyboard(show: Boolean): Modifier {
    // Read even when not showing: a saved value left unread would answer for the next field opened in this place, which
    // then wouldn't take focus
    var openKeyboard by rememberSaveable(show) { mutableStateOf(show) }
    if (!show) return this
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequester) {
        if (openKeyboard) {
            focusRequester.requestFocus()
            openKeyboard = false
        }
    }
    return this.focusRequester(focusRequester)
}

/** Runs [request], which scrolls what is typed in into view, at first and as the soft keyboard takes its room. */
@Composable
internal fun KeepInViewAsKeyboardOpens(request: suspend () -> Unit) {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(Unit) {
        snapshotFlow { ime.getBottom(density) }.collectLatest {
            // The next frame, once what scrolls is laid out in the room the keyboard now leaves
            withFrameNanos {}
            request()
        }
    }
}

/**
 * Keeps the whole field after this, its label and outline included, above the soft keyboard while it has focus, or as
 * much of a tall one as fits. A text field by itself keeps only the line being typed in view.
 */
@Composable
internal fun Modifier.wholeAboveKeyboard(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    if (focused) KeepInViewAsKeyboardOpens { requester.bringIntoView() }
    return bringIntoViewRequester(requester).onFocusChanged { focused = it.hasFocus }
}

/**
 * For TextField, this modifier will clear focus when soft
 * keyboard is hidden.
 */
@Composable
internal fun Modifier.clearFocusOnSoftKeyboardHide(
    onFocusCleared: (() -> Unit)? = null,
): Modifier {
    var isFocused by remember { mutableStateOf(false) }
    var keyboardShowedSinceFocused by remember { mutableStateOf(false) }
    if (isFocused) {
        val imeVisible = isSoftKeyboardVisible()
        val focusManager = LocalFocusManager.current
        LaunchedEffect(imeVisible) {
            if (imeVisible) {
                keyboardShowedSinceFocused = true
            } else if (keyboardShowedSinceFocused) {
                focusManager.clearFocus()
                onFocusCleared?.invoke()
            }
        }
    }

    return this.onFocusChanged {
        if (isFocused != it.isFocused) {
            if (isFocused) {
                keyboardShowedSinceFocused = false
            }
            isFocused = it.isFocused
        }
    }
}
