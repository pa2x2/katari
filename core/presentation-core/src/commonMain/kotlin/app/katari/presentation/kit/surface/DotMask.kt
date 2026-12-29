package app.katari.presentation.kit.surface

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.sqrt

/** How large the dot at a spot of a [DotMask] is: 0 is none, and from [TOUCHING_DOTS] dots run into one another. */
internal fun interface DotSize {
    fun at(x: Float, y: Float, area: IntSize): Float
}

/**
 * Printer's dots, solid white on nothing, in a grid turned by 45° as manga's screentone is. There are thousands of
 * them, so they are drawn away from the main thread and kept as one picture: null until the first is ready, and the
 * previous one while the area that [area] reads changes. Nothing is drawn while the area is empty.
 */
@Composable
internal fun rememberDotMask(dots: DotSize, area: () -> IntSize): State<ImageBitmap?> {
    val currentArea by rememberUpdatedState(area)
    val spacing = with(LocalDensity.current) { DotSpacing.toPx() }
    return produceState<ImageBitmap?>(null, dots, spacing) {
        snapshotFlow { currentArea() }
            .filter { it.width > 0 && it.height > 0 }
            .collectLatest { size -> value = withContext(Dispatchers.Default) { drawDots(size, spacing, dots) } }
    }
}

private fun drawDots(area: IntSize, spacing: Float, dots: DotSize): ImageBitmap {
    val mask = ImageBitmap(area.width, area.height)
    val canvas = Canvas(mask)
    val paint = Paint().apply {
        color = Color.White
        isAntiAlias = true
    }
    // A grid turned by 45° is rows half a diagonal apart, every other one shifted by as much
    val step = spacing * sqrt(2f) / 2
    for (row in 0..ceil(area.height / step).toInt()) {
        val y = row * step
        for (column in row % 2..ceil(area.width / step).toInt() step 2) {
            val x = column * step
            val radius = spacing * dots.at(x, y, area)
            if (radius > SMALLEST_RADIUS) canvas.drawCircle(Offset(x, y), radius, paint)
        }
    }
    return mask
}

/** The size, in shares of the dots' spacing, at which a dot fills its place to the corners. */
internal const val TOUCHING_DOTS = 0.71f

/** How far apart printer's dots are. */
internal val DotSpacing = 5.dp

// In pixels. A smaller dot is only a grey smudge
private const val SMALLEST_RADIUS = 0.4f
