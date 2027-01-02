package app.katari.presentation.kit.shortcut

import androidx.compose.ui.input.key.KeyEvent

actual val KeyEvent.isCanceled: Boolean get() = nativeKeyEvent.isCanceled
