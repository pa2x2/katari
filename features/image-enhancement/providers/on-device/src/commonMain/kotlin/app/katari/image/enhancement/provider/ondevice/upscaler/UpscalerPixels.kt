package app.katari.image.enhancement.provider.ondevice.upscaler

import app.katari.model.image.ArgbPixels
import app.katari.model.image.extended

/** The pixels grown right and down to sides that are multiples of [multiple], repeating the last column and row. */
internal fun ArgbPixels.paddedToMultiple(multiple: Int): ArgbPixels =
    extended(right = (multiple - width % multiple) % multiple, bottom = (multiple - height % multiple) % multiple)

/** Red, green and blue planes in [0, 1], as upscalers read them. */
internal fun ArgbPixels.planes(): FloatArray {
    val plane = width * height
    val planes = FloatArray(3 * plane)
    for (index in 0 until plane) {
        val pixel = values[index]
        planes[index] = ((pixel shr 16) and 0xFF) / 255f
        planes[plane + index] = ((pixel shr 8) and 0xFF) / 255f
        planes[2 * plane + index] = (pixel and 0xFF) / 255f
    }
    return planes
}

/** Opaque pixels from [planes] of red, green and blue, clamped to [0, 1] since upscalers overshoot at edges. */
internal fun pixels(planes: FloatArray, width: Int, height: Int): ArgbPixels {
    val plane = width * height
    require(planes.size == 3 * plane) { "Upscaler wrote ${planes.size} values for $width×$height pixels" }
    val values = IntArray(plane) { index ->
        val red = channel(planes[index])
        val green = channel(planes[plane + index])
        val blue = channel(planes[2 * plane + index])
        (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
    }
    return ArgbPixels(width, height, values)
}

private fun channel(value: Float): Int = (value.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
