package app.katari.presentation.kit.shortcut

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import app.katari.presentation.kit.focus.FocusRoot
import app.katari.presentation.kit.focus.FocusRootScope

/**
 * An overlay's layer for the keyboard, for as long as it is shown: its shortcuts cover those of the screen under it,
 * and focus moves into it and back to where it was after ([FocusRootScope]). One that isn't [focusable], such as what a
 * field suggests as it is typed in, leaves focus where it is.
 */
@Composable
internal fun KeyboardShortcutLayer(focusable: Boolean = true, content: @Composable () -> Unit) {
    if (focusable) {
        FocusRootScope(overlay = true) { root -> ShortcutLayerScope(root, content = content) }
    } else {
        ShortcutLayerScope(focus = null, content = content)
    }
}

/**
 * A layer of shortcuts alone, whose arrow keys move through [focus]. While it isn't [open], the shortcuts in [content]
 * belong to what is around it.
 */
@Composable
internal fun ShortcutLayerScope(focus: FocusRoot?, open: Boolean = true, content: @Composable () -> Unit) {
    val registry = LocalKeyboardShortcuts.current
    if (registry == null) {
        content()
        return
    }
    val around = LocalShortcutLayer.current
    val layer = remember(registry) { ShortcutLayer() }
    SideEffect { layer.focus = focus }
    if (open) {
        DisposableEffect(layer) {
            registry.open(layer)
            onDispose { registry.close(layer) }
        }
    }
    CompositionLocalProvider(LocalShortcutLayer provides if (open) layer else around, content = content)
}

/** Null at the window's own level, under every overlay. */
internal val LocalShortcutLayer = staticCompositionLocalOf<ShortcutLayer?> { null }
