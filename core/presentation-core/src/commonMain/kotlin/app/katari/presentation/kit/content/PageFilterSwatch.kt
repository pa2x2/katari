package app.katari.presentation.kit.content

import androidx.annotation.ColorInt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.PageBackgroundColors
import app.katari.presentation.kit.theme.PageOverlayColors

/**
 * The colour a reader's colour filter makes: [argb] laid over a white and a black page in [blendMode], as the reader
 * lays it over pages, such as beside the sliders that mix it. Both pages show, since some modes only change one of
 * them, such as Screen, which leaves white as it is.
 */
@Composable
fun PageFilterSwatch(@ColorInt argb: Int, blendMode: BlendMode, modifier: Modifier = Modifier) {
    val shape = KatariTheme.shapes.extraSmall
    Canvas(
        modifier = modifier
            .size(SWATCH_WIDTH, SWATCH_HEIGHT)
            .clip(shape)
            .border(KatariTheme.sizes.border, KatariTheme.colors.outlineVariant, shape)
            // So the filter blends with the pages drawn under it rather than with what is behind the swatch
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        drawRect(PageBackgroundColors.white)
        drawPath(
            Path().apply {
                moveTo(size.width, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            },
            PageBackgroundColors.black,
        )
        drawRect(PageOverlayColors.filter(argb), blendMode = blendMode)
    }
}

private val SWATCH_WIDTH = 40.dp
private val SWATCH_HEIGHT = 28.dp
