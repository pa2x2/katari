package app.katari.model.image

/** The [width]×[height] pixels whose top left corner is at [left], [top]. */
fun ArgbPixels.cropped(left: Int, top: Int, width: Int, height: Int): ArgbPixels {
    require(left >= 0 && top >= 0 && left + width <= this.width && top + height <= this.height)
    val values = IntArray(width * height)
    for (y in 0 until height) System.arraycopy(this.values, (top + y) * this.width + left, values, y * width, width)
    return ArgbPixels(width, height, values)
}

/**
 * The pixels grown by [left], [top], [right] and [bottom], repeating the edge pixels outward, so that models reading a
 * neighbourhood around every pixel find one at the image's edges too.
 */
fun ArgbPixels.extended(left: Int = 0, top: Int = 0, right: Int = 0, bottom: Int = 0): ArgbPixels {
    if (left == 0 && top == 0 && right == 0 && bottom == 0) return this
    val grownWidth = width + left + right
    val grownHeight = height + top + bottom
    val values = IntArray(grownWidth * grownHeight)
    for (y in 0 until grownHeight) {
        val row = (y - top).coerceIn(0, height - 1) * width
        for (x in 0 until grownWidth) {
            values[y * grownWidth + x] = this.values[row + (x - left).coerceIn(0, width - 1)]
        }
    }
    return ArgbPixels(grownWidth, grownHeight, values)
}
