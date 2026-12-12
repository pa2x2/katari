package app.katari.presentation.kit.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor

/** The edge of the video or page image that a [MediaScrim] darkens. */
enum class MediaScrimEdge { Top, Bottom }

/**
 * A shade that fades from the media scrim at [edge] to nothing, laid behind controls and captions placed along that
 * edge of a video or page image so they stay readable while the image shows through. Its content takes the media
 * content colour.
 */
@Composable
fun MediaScrim(
    edge: MediaScrimEdge,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = KatariTheme.colors
    val stops = when (edge) {
        MediaScrimEdge.Top -> arrayOf(0f to colors.mediaScrim, 1f to Color.Transparent)
        MediaScrimEdge.Bottom -> arrayOf(0f to Color.Transparent, 1f to colors.mediaScrim)
    }
    CompositionLocalProvider(LocalContentColor provides colors.onMedia) {
        Box(modifier = modifier.background(Brush.verticalGradient(*stops)), content = content)
    }
}
