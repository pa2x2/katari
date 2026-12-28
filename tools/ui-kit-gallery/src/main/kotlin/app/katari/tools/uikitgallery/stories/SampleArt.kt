package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.content.coverFrame
import app.katari.presentation.kit.theme.KatariTheme
import androidx.compose.ui.graphics.Canvas as PictureCanvas

/** A drawn stand-in for a cover or still, so the gallery ships no artwork; [seed] picks its colours. */
@Composable
fun SampleArt(seed: Int, modifier: Modifier = Modifier) {
    val accents = KatariTheme.chart.accents
    val back = accents[seed.mod(accents.size)]
    val front = accents[(seed + 2).mod(accents.size)]
    Canvas(modifier.fillMaxSize()) { drawSampleArt(back, front) }
}

/** [SampleArt] in a book cover's frame. */
@Composable
fun SampleCover(seed: Int, modifier: Modifier = Modifier) {
    SampleArt(seed, modifier.aspectRatio(COVER_RATIO).coverFrame())
}

/** [SampleArt] as the picture a component takes instead of drawing one. */
@Composable
fun rememberSamplePicture(seed: Int = 1): ImageBitmap {
    val accents = KatariTheme.chart.accents
    return remember(accents, seed) {
        ImageBitmap(PICTURE_WIDTH, PICTURE_WIDTH * 3 / 2).also { picture ->
            val size = Size(picture.width.toFloat(), picture.height.toFloat())
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, PictureCanvas(picture), size) {
                drawSampleArt(accents[seed.mod(accents.size)], accents[(seed + 2).mod(accents.size)])
            }
        }
    }
}

private fun DrawScope.drawSampleArt(back: Color, front: Color) {
    drawRect(Brush.verticalGradient(listOf(back, front)))
    drawCircle(back, radius = size.minDimension / 3, center = center)
    drawRect(front, topLeft = Offset(0f, size.height * HORIZON))
}

private const val PICTURE_WIDTH = 800
private const val HORIZON = 0.8f
private const val COVER_RATIO = 2f / 3f
