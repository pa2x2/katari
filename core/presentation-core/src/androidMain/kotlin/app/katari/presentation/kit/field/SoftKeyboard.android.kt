package app.katari.presentation.kit.field

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable

@Composable
internal actual fun isSoftKeyboardVisible(): Boolean = WindowInsets.isImeVisible
