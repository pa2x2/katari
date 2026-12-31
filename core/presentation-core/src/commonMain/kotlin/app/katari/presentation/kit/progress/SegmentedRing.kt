package app.katari.presentation.kit.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.color
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * How much of a whole made of [total] parts is done, as a ring cut into one piece per part, such as a group of
 * chapters' download button. Past eight parts each piece stands for a share of them.
 *
 * Pieces light up clockwise from the top for the [done] parts, and a fraction of a part fills its own piece. [failed]
 * parts take the last pieces in the error colour. While some but not all parts are done, at least one piece is lit and
 * one isn't, and the same holds for failed parts, so the ring never looks untouched, complete or wholly failed when it
 * isn't. A single part is a whole ring. Given a [wavelength], the piece under way is a wave with waves that long, which
 * stands still while the piece fills, as a running download's progress indicator does, so work going on reads apart from
 * work waiting.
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
    wavelength: Dp? = null,
) {
    val color = ContentTone.Secondary.color()
    val failedColor = ContentTone.Error.color()
    Canvas(modifier = modifier.size(KatariTheme.sizes.icon)) {
        drawSegments(total, done, failed, wavelength?.toPx(), color, failedColor)
    }
}

/**
 * A [SegmentedRing] of the same size with all of its [total] parts done and its inside filled. It is one shape, because
 * a disc and a ring drawn apart show a seam where they meet, or a darker band where a see-through [color] overlaps.
 */
internal fun DrawScope.drawSegmentedDisc(total: Int, color: Color) {
    val pieces = minOf(total, MAX_PIECES)
    val radius = size.minDimension * RING_RADIUS
    val halfWidth = size.minDimension * RING_WIDTH / 2
    if (pieces <= 1) {
        drawCircle(color, radius + halfWidth)
        return
    }
    val step = 360f / pieces
    val gap = pieceGap(pieces)
    val outer = Rect(center, radius + halfWidth)
    // Everything turns clockwise, so that what overlaps adds up instead of cancelling out
    val path = Path()
    path.addOval(Rect(center, radius - halfWidth), Path.Direction.Clockwise)
    repeat(pieces) { index ->
        val startAngle = -90f + index * step + gap / 2
        val sweepAngle = step - gap
        path.moveTo(center.x, center.y)
        path.arcTo(outer, startAngle, sweepAngle, forceMoveTo = false)
        path.close()
        for (end in listOf(startAngle, startAngle + sweepAngle)) {
            path.addOval(Rect(pointOnRing(radius, end), halfWidth), Path.Direction.Clockwise)
        }
    }
    drawPath(path, color)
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
    wavelength: Float?,
    color: Color,
    failedColor: Color,
) {
    if (total <= 0) return
    val ring = ringPieces(total, done, failed)
    val pieces = ring.count
    val lit = ring.lit
    val failedPieces = ring.failed
    val waving = if (wavelength != null) lit.toInt().takeIf { it < pieces - failedPieces } else null

    // The ring's centre line and width in the Material Symbols circle icons, which span 960 units
    val radius = size.minDimension * RING_RADIUS
    val litStroke = Stroke(width = size.minDimension * RING_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val dimStroke =
        Stroke(width = litStroke.width * DIM_PIECE_WIDTH_RATIO, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val dimColor = color.copy(alpha = DIM_PIECE_ALPHA)
    val step = 360f / pieces
    val gap = pieceGap(pieces)
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arcSize = Size(radius * 2, radius * 2)
    val amplitude = size.minDimension * WAVE_AMPLITUDE
    fun piece(index: Int, share: Float, pieceColor: Color, stroke: Stroke) {
        val startAngle = -90f + index * step + gap / 2
        val sweepAngle = (step - gap) * share
        if (wavelength == null || index != waving) {
            drawArc(pieceColor, startAngle, sweepAngle, useCenter = false, topLeft, arcSize, style = stroke)
            return
        }
        // The wave is measured from the piece's start, so its lit share rides the same wave as the rest of it
        val samples = ceil(sweepAngle / WAVE_SAMPLE_DEGREES).toInt().coerceAtLeast(2)
        val path = Path()
        for (sample in 0..samples) {
            val angle = sweepAngle * sample / samples
            val distance = radius * angle.toRadians()
            val pointRadius =
                radius + amplitude * sin(2 * PI.toFloat() * distance / wavelength)
            val point = pointOnRing(pointRadius, startAngle + angle)
            if (sample == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        drawPath(path, pieceColor, style = stroke)
    }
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

/** The angle between two neighbouring pieces' ends, before their round caps. */
private fun pieceGap(pieces: Int) =
    if (pieces == 1) 0f else minOf(MAX_PIECE_GAP_DEGREES, 360f / pieces * PIECE_GAP_RATIO)

private fun DrawScope.pointOnRing(radius: Float, degrees: Float): Offset {
    val angle = degrees.toRadians()
    return Offset(center.x + radius * cos(angle), center.y + radius * sin(angle))
}

private fun Float.toRadians() = this * PI.toFloat() / 180f

private const val MAX_PIECES = 8
private const val RING_RADIUS = 365f / 960f
private const val RING_WIDTH = 70f / 960f
private const val DIM_PIECE_WIDTH_RATIO = 0.6f
private const val DIM_PIECE_ALPHA = 0.45f
private const val MAX_PIECE_GAP_DEGREES = 26f
private const val PIECE_GAP_RATIO = 0.3f

// The wave's height either side of the ring, as a share of the ring's size, close to a single chapter's wavy download
// indicator
private const val WAVE_AMPLITUDE = 0.025f
private const val WAVE_SAMPLE_DEGREES = 3f
