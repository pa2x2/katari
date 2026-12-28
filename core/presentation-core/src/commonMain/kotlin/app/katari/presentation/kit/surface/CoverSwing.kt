package app.katari.presentation.kit.surface

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Where a cover of [size] is as it swings around its left edge, or its right one when [mirrored]: at 0 shut, at 1 open.
 * The edge that comes toward the person grows by [nearer] at the top and at the bottom, the same for a cover of any
 * size, so an open cover stays within the room between a grid's rows and its edges. Compose's own rotation grows it with
 * the cover, by far more than that room, and by its own measure on each platform.
 */
internal class CoverSwing(private val size: Size, open: Float, val mirrored: Boolean, nearer: Float) {
    private val angle = (open * OPEN_DEGREES).coerceIn(0f, MOST_DEGREES) * PI.toFloat() / 180

    /** How far the cover is turned away from the light, from 0 to 1. */
    val turned = sin(angle)
    private val growth = 1 + 2 * nearer * turned / size.height

    val matrix: Matrix = Matrix().also { matrix ->
        val depth = (1 / growth - 1) / size.width
        matrix[0, 0] = cos(angle)
        matrix[0, 1] = depth * size.height / 2
        matrix[0, 3] = depth
        if (mirrored) {
            val flip = Matrix().apply {
                translate(size.width)
                scale(-1f, 1f)
            }
            val turn = Matrix(matrix.values.copyOf())
            matrix.setFrom(flip)
            matrix *= turn
            matrix *= flip
        }
    }

    /** How wide the cover looks. */
    val width = min(size.width, size.width * cos(angle) * growth)

    /** The edge that isn't bound. */
    val freeEdge = if (mirrored) size.width - width else width

    fun outline() = Path().apply {
        val corners = listOf(
            Offset.Zero,
            Offset(size.width, 0f),
            Offset(size.width, size.height),
            Offset(0f, size.height),
        ).map(matrix::map)
        corners.forEachIndexed { index, corner ->
            if (index == 0) moveTo(corner.x, corner.y) else lineTo(corner.x, corner.y)
        }
        close()
    }
}

/** The share of its width that even a small open cover takes no more than, which the page inside leaves free. */
internal const val OPEN_SHARE = 0.25f
private const val OPEN_DEGREES = 77f
private const val MOST_DEGREES = 88f
