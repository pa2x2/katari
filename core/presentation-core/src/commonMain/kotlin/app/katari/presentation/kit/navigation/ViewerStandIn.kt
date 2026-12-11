package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalKatariColors

/**
 * What a full-screen viewer shows in place of its picture while it has none to show, such as the player's loading or
 * problem screen. It follows the theme as [ViewerPanel]s do, and the media content colours inside are its own, so the
 * controls it shares with the picture's overlays, such as the player's back button and title, read on it.
 */
@Composable
fun ViewerStandIn(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = KatariTheme.colors
    val standInColors = remember(colors) { colors.forViewerSurface() }
    Box(modifier = modifier.background(SurfaceContainer.Background)) {
        CompositionLocalProvider(LocalKatariColors provides standInColors) {
            content()
        }
    }
}
