package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Themes a full-screen video viewer, such as the player, with its panels, settings, dialogs and loading screen, in the
 * user's theme made dark, even in a light app. Its panels are see-through over the picture and the black around it,
 * which turn a light theme's panel grey under that theme's dark text. A reader's pages have
 * [app.katari.presentation.kit.content.PageCanvas] instead.
 */
@Composable
fun VideoViewerTheme(content: @Composable () -> Unit) {
    KatariTheme(dark = true) {
        CompositionLocalProvider(LocalContentColor provides KatariTheme.colors.onMedia, content = content)
    }
}
