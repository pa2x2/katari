package app.katari.core.pdf.page

/**
 * Takes a page's own coordinates, which grow upwards from anywhere and don't know the page is shown turned, to points
 * from the top left corner of the page as it is shown.
 */
internal class PdfPageSpace(
    private val left: Float,
    private val bottom: Float,
    private val right: Float,
    private val top: Float,
    private val quarterTurns: Int,
) {
    val width: Float get() = if (quarterTurns % 2 == 0) right - left else top - bottom
    val height: Float get() = if (quarterTurns % 2 == 0) top - bottom else right - left

    fun x(x: Float, y: Float): Float = when (quarterTurns) {
        1 -> y - bottom
        2 -> right - x
        3 -> top - y
        else -> x - left
    }

    fun y(x: Float, y: Float): Float = when (quarterTurns) {
        1 -> x - left
        2 -> y - bottom
        3 -> right - x
        else -> top - y
    }

    /** The y of a point that may leave open either coordinate; null when it leaves open the one that matters. */
    fun top(x: Float?, y: Float?): Float? =
        if ((if (quarterTurns % 2 == 0) y else x) == null) null else y(x ?: 0f, y ?: 0f)

    fun area(left: Float, bottom: Float, right: Float, top: Float): PdfArea {
        val x1 = x(left, bottom)
        val x2 = x(right, top)
        val y1 = y(left, bottom)
        val y2 = y(right, top)
        return PdfArea(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2))
    }

    /** The areas in [boxes], which has the left, bottom, right and top of each. */
    fun areas(boxes: FloatArray): List<PdfArea> = List(boxes.size / 4) { index ->
        area(boxes[index * 4], boxes[index * 4 + 1], boxes[index * 4 + 2], boxes[index * 4 + 3])
    }

    /** Whether text written towards [directionX], [directionY] reads from left to right on the page as shown. */
    fun isUpright(directionX: Float, directionY: Float): Boolean {
        val across = x(directionX, directionY) - x(0f, 0f)
        val down = y(directionX, directionY) - y(0f, 0f)
        return across > 0 && down in -across * MAX_SLOPE..across * MAX_SLOPE
    }

    private companion object {
        /** A scan's lines run a little askew. */
        const val MAX_SLOPE = 0.1f
    }
}
