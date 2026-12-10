package app.katari.presentation.kit.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import app.katari.presentation.kit.theme.KatariTheme
import kotlin.math.roundToInt

/**
 * How much of a whole made of [total] parts is done, as a ring cut into one piece per part, such as a group of
 * chapters' download button. Past eight parts each piece stands for a share of them.
 *
 * Pieces light up clockwise from the top for the [done] parts, and a fraction of a part fills its own piece. [failed]
 * parts take the last pieces in the error colour. While some but not all parts are done, at least one piece is lit and
 * one isn't, and the same holds for failed parts, so the ring never looks untouched, complete or wholly failed when it
 * isn't. A single part is a whole ring.
 *
 * The ring sits where a Material Symbols circle icon draws its ring, so an icon of the same size drawn over it lands
 * inside it.
 */
@Composable
fun SegmentedRing(
    total: Int,
    done: Float,
    modifier: Modifier = Modifier,
    failed: Int = 0,
) {
    val colors = KatariTheme.colors
    val color = colors.onSurfaceVariant
    val failedColor = colors.error
    Canvas(modifier = modifier.size(KatariTheme.sizes.icon)) {
        drawSegments(total, done, failed, color, failedColor)
    }
}

/** Fills the inside of a [SegmentedRing] of the same size, up to its pieces' inner edge. */
internal fun DrawScope.drawSegmentedRingInside(color: Color) {
    drawCircle(color = color, radius = size.minDimension * (RING_RADIUS - RING_WIDTH / 2))
}

/**
 * How many pieces a [SegmentedRing] has, how many of them are lit (a fraction for a piece partly lit) and how many show
 * failed parts, which take the last pieces.
 */
internal class RingPieces(val count: Int, val lit: Float, val failed: Int)

internal fun ringPieces(total: Int, done: Float, failed: Int): RingPieces {
    val count = minOf(total, MAX_PIECES)
    val scale = count.toFloat() / total
    fun piecesFor(parts: Int) =
        (parts * scale).roundToInt().let { if (parts in 1 until total) it.coerceIn(1, count - 1) else it }
    val failedPieces = piecesFor(failed)
    val whole = done.toInt().coerceIn(0, total)
    // The part under way fills from where the whole parts' pieces end to where they end with it, so the ring never
    // steps back when shares of a part round to whole pieces
    val from = piecesFor(whole)
    val lit = (from + (piecesFor(minOf(whole + 1, total)) - from) * (done - whole))
        .coerceAtMost((count - failedPieces).toFloat())
    return RingPieces(count, lit, failedPieces)
}

private fun DrawScope.drawSegments(
    total: Int,
    done: Float,
    failed: Int,
    color: Color,
    failedColor: Color,
) {
    if (total <= 0) return
    val ring = ringPieces(total, done, failed)
    val pieces = ring.count
    val lit = ring.lit
    val failedPieces = ring.failed

    // The ring's centre line and width in the Material Symbols circle icons, which span 960 units
    val radius = size.minDimension * RING_RADIUS
    val litStroke = Stroke(width = size.minDimension * RING_WIDTH, cap = StrokeCap.Round)
    val dimStroke = Stroke(width = litStroke.width * DIM_PIECE_WIDTH_RATIO, cap = StrokeCap.Round)
    val dimColor = color.copy(alpha = DIM_PIECE_ALPHA)
    val step = 360f / pieces
    val gap = if (pieces == 1) 0f else minOf(MAX_PIECE_GAP_DEGREES, step * PIECE_GAP_RATIO)
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arcSize = Size(radius * 2, radius * 2)
    fun piece(index: Int, share: Float, pieceColor: Color, stroke: Stroke) = drawArc(
        color = pieceColor,
        startAngle = -90f + index * step + gap / 2,
        sweepAngle = (step - gap) * share,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = stroke,
    )
    repeat(pieces) { index ->
        val litShare = (lit - index).coerceIn(0f, 1f)
        when {
            index >= pieces - failedPieces -> piece(index, 1f, failedColor, litStroke)
            litShare >= 1f -> piece(index, 1f, color, litStroke)
            else -> {
                piece(index, 1f, dimColor, dimStroke)
                if (litShare > 0f) piece(index, litShare, color, litStroke)
            }
        }
    }
}

private const val MAX_PIECES = 8
private const val RING_RADIUS = 365f / 960f
private const val RING_WIDTH = 70f / 960f
private const val DIM_PIECE_WIDTH_RATIO = 0.6f
private const val DIM_PIECE_ALPHA = 0.45f
private const val MAX_PIECE_GAP_DEGREES = 26f
private const val PIECE_GAP_RATIO = 0.3f
