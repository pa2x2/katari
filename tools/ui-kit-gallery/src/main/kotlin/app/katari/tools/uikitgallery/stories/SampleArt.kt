package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import app.katari.presentation.kit.content.coverFrame
import app.katari.presentation.kit.theme.KatariTheme

/** A drawn stand-in for a cover or still, so the gallery ships no artwork; [seed] picks its colours. */
@Composable
fun SampleArt(seed: Int, modifier: Modifier = Modifier) {
    val accents = KatariTheme.chart.accents
    val back = accents[seed.mod(accents.size)]
    val front = accents[(seed + 2).mod(accents.size)]
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(back, front)))
        drawCircle(back, radius = size.minDimension / 3, center = center)
        drawRect(front, topLeft = Offset(0f, size.height * HORIZON))
    }
}

/** [SampleArt] in a book cover's frame. */
@Composable
fun SampleCover(seed: Int, modifier: Modifier = Modifier) {
    SampleArt(seed, modifier.aspectRatio(COVER_RATIO).coverFrame())
}

private const val HORIZON = 0.8f
private const val COVER_RATIO = 2f / 3f
