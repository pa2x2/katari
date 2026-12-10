package eu.kanade.tachiyomi.ui.browse.immersive

import androidx.compose.runtime.Composable
import app.katari.entry.viewer.chrome.ui.window.ViewerFullScreen
import app.katari.entry.viewer.chrome.ui.window.ViewerFullScreenShortcut
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.window.LocalWindowFullScreen
import app.katari.presentation.kit.window.WindowFullScreen

/**
 * The immersive view's full screen, as the readers and the player have it: F switches it beside the window's F11, Esc
 * leaves it before it leaves the immersive view, and leaving the immersive view puts the window back as it was. The
 * [content] gets the window's full screen to offer it, or null where the window has none, as on Android.
 */
@Composable
internal fun EntryImmersiveFullScreen(content: @Composable (WindowFullScreen?) -> Unit) {
    val fullScreen = LocalWindowFullScreen.current
    ViewerFullScreen(fullScreen) {
        if (fullScreen != null) {
            KeyboardShortcutHandler(ViewerFullScreenShortcut, onTrigger = fullScreen::toggle)
        }
        content(fullScreen)
    }
}
