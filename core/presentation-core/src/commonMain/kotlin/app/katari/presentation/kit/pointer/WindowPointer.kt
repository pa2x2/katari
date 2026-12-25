package app.katari.presentation.kit.pointer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether the window is worked with a mouse. Only then does the kit show what needs one: right-click menus and Ctrl- and
 * Shift-click selection, scrollbars, tooltips and row buttons on hover, the hand cursor over what a click acts on, and
 * text that can be selected and copied.
 */
internal val LocalWindowHasMouse = staticCompositionLocalOf { PlatformWindowHasMouse }

/**
 * Shows [content] as in a window worked with a mouse, or one that isn't, such as a phone's look in the desktop gallery.
 * The apps leave this to their platform.
 */
@Composable
fun ProvideWindowHasMouse(hasMouse: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalWindowHasMouse provides hasMouse, content = content)
}

/**
 * Desktop windows have a mouse. Android windows count as touch whatever input devices are attached, so a mouse there
 * keeps the touch behaviour.
 */
internal expect val PlatformWindowHasMouse: Boolean
