package app.katari.presentation.kit.shortcut

import androidx.compose.ui.input.key.KeyEvent

/** Whether the system took the press back, as when the window lost the keys: what it began ends without acting. */
expect val KeyEvent.isCanceled: Boolean
