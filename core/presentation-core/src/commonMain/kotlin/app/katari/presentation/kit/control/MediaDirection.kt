package app.katari.presentation.kit.control

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * Lays out left to right, in every language, the parts of a video, a clip or a chapter in a feed that have sides of
 * their own: a timeline with its times, previous and next buttons, pages side by side. Everything else beside them,
 * such as a title or a sheet, follows the app's language and stays outside.
 */
@Composable
fun MediaDirection(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
}
