package app.katari.presentation.kit.focus

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import app.katari.presentation.kit.shortcut.toKeyPress

@Composable
internal actual fun KeysWithoutFocus(root: FocusRoot, isAppWindow: Boolean) {
    val view = LocalView.current
    val activity = LocalActivity.current
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    DisposableEffect(root, view, activity, back, isAppWindow) {
        val goBack = { back?.goBack(leavesApp = isAppWindow && activity?.isTaskRoot != false) ?: false }
        root.goBack = goBack
        val listener = ViewCompat.OnUnhandledKeyEventListenerCompat { _, native ->
            val event = KeyEvent(native)
            if (event.type != KeyEventType.KeyDown) return@OnUnhandledKeyEventListenerCompat false
            val press = event.toKeyPress()
            when {
                press.focusMove() is FocusMove.Page -> root.onKey(press)
                isAppWindow && press == EscapePress -> goBack()
                else -> false
            }
        }
        ViewCompat.addOnUnhandledKeyEventListener(view, listener)
        onDispose {
            root.goBack = null
            ViewCompat.removeOnUnhandledKeyEventListener(view, listener)
        }
    }
}

/** Escape closes pages, never the app: with nothing left to go back to, which [leavesApp], it does nothing. */
private fun OnBackPressedDispatcher.goBack(leavesApp: Boolean): Boolean {
    if (leavesApp && !hasEnabledCallbacks()) return false
    onBackPressed()
    return true
}
