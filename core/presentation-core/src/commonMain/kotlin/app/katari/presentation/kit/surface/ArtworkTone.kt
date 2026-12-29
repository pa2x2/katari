package app.katari.presentation.kit.surface

import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt

/**
 * Where a picture is light and where it is dark, for a [ScreentoneBackdrop] to print. [argb] holds its pixels row by
 * row; a small copy about a hundred pixels wide is enough, as each dot stands for one spot of it. The lightest and
 * darkest spots are stretched to white and black, so a pale or grey cover prints as well as a vivid one.
 */
class ArtworkTone(argb: IntArray, private val width: Int, private val height: Int) {
    private val lightness: FloatArray = FloatArray(argb.size) { luma(argb[it]) }.stretched()

    /** How light, 0..1, the spot at [x] and [y] of an area is when the picture covers the area. */
    internal fun lightnessAt(x: Float, y: Float, areaWidth: Int, areaHeight: Int): Float {
        val scale = maxOf(areaWidth.toFloat() / width, areaHeight.toFloat() / height)
        // From the pixels' middles, so a large area gets a smooth picture instead of squares
        val column = ((x + (width * scale - areaWidth) / 2) / scale - 0.5f).coerceIn(0f, width - 1f)
        val row = ((y + (height * scale - areaHeight) * SHOWN_FROM) / scale - 0.5f).coerceIn(0f, height - 1f)
        val left = column.toInt()
        val top = row.toInt()
        return lerp(
            lerp(pixel(left, top), pixel(left + 1, top), column - left),
            lerp(pixel(left, top + 1), pixel(left + 1, top + 1), column - left),
            row - top,
        )
    }

    private fun pixel(column: Int, row: Int): Float =
        lightness[row.coerceAtMost(height - 1) * width + column.coerceAtMost(width - 1)]
}

private fun luma(argb: Int): Float =
    (RED * (argb shr 16 and 0xFF) + GREEN * (argb shr 8 and 0xFF) + BLUE * (argb and 0xFF)) / 0xFF

/** The few most extreme spots don't count, or one white letter would leave a dark cover dark. */
private fun FloatArray.stretched(): FloatArray {
    val sorted = sortedArray()
    val darkest = sorted[(lastIndex * EXTREMES).roundToInt()]
    val lightest = sorted[(lastIndex * (1 - EXTREMES)).roundToInt()]
    val range = (lightest - darkest).coerceAtLeast(LEAST_RANGE)
    val middle = (lightest + darkest) / 2
    return FloatArray(size) { ((this[it] - middle) / range + 0.5f).coerceIn(0f, 1f) }
}

private const val RED = 0.299f
private const val GREEN = 0.587f
private const val BLUE = 0.114f

private const val EXTREMES = 0.02f

// A picture of nearly one shade stays one shade instead of having its noise stretched
private const val LEAST_RANGE = 0.12f

// A cover's faces and lettering are mostly in its upper half
private const val SHOWN_FROM = 0.28f
