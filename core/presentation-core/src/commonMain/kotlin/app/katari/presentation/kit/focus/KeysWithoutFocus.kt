package app.katari.presentation.kit.focus

import androidx.compose.runtime.Composable

/**
 * What the keys do while nothing is focused, when Android gives them to no composable: those that move by the screen go
 * to [root], and Escape goes back in the app's own window ([isAppWindow]), as it does on the desktop, whose window
 * takes both itself. A dialog's window closes on Escape by itself.
 */
@Composable
internal expect fun KeysWithoutFocus(root: FocusRoot, isAppWindow: Boolean)
