package app.katari.core.pdf.page

import app.katari.core.pdf.outline.PdfTarget

/**
 * The size of a page as it is shown, and where on it places are. A page's own coordinates grow upwards from anywhere
 * and don't know the page is shown turned; this takes them to points from the top left corner of the page as it is
 * shown.
 */
class PdfPageSpace internal constructor(
    private val left: Float,
    private val bottom: Float,
    private val right: Float,
    private val top: Float,
    private val quarterTurns: Int,
) {
    val width: Float get() = if (quarterTurns % 2 == 0) right - left else top - bottom
    val height: Float get() = if (quarterTurns % 2 == 0) top - bottom else right - left

    /** How far below the top of the page [target] is, or null when it means the page as a whole. */
    fun topOf(target: PdfTarget): Float? = top(target.x, target.y)

    internal fun x(x: Float, y: Float): Float = when (quarterTurns) {
        1 -> y - bottom
        2 -> right - x
        3 -> top - y
        else -> x - left
    }

    internal fun y(x: Float, y: Float): Float = when (quarterTurns) {
        1 -> x - left
        2 -> y - bottom
        3 -> right - x
        else -> top - y
    }

    /** The y of a point that may leave open either coordinate; null when it leaves open the one that matters. */
    internal fun top(x: Float?, y: Float?): Float? =
        if ((if (quarterTurns % 2 == 0) y else x) == null) null else y(x ?: 0f, y ?: 0f)

    internal fun area(left: Float, bottom: Float, right: Float, top: Float): PdfArea {
        val x1 = x(left, bottom)
        val x2 = x(right, top)
        val y1 = y(left, bottom)
        val y2 = y(right, top)
        return PdfArea(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2))
    }

    /** The areas in [boxes], which has the left, bottom, right and top of each. */
    internal fun areas(boxes: FloatArray): List<PdfArea> = List(boxes.size / 4) { index ->
        area(boxes[index * 4], boxes[index * 4 + 1], boxes[index * 4 + 2], boxes[index * 4 + 3])
    }

    /** Whether text written towards [directionX], [directionY] reads from left to right on the page as shown. */
    internal fun isUpright(directionX: Float, directionY: Float): Boolean {
        val across = x(directionX, directionY) - x(0f, 0f)
        val down = y(directionX, directionY) - y(0f, 0f)
        return across > 0 && down in -across * MAX_SLOPE..across * MAX_SLOPE
    }

    private companion object {
        /** A scan's lines run a little askew. */
        const val MAX_SLOPE = 0.1f
    }
}
