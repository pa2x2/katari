package app.katari.image.enhancement.runtime.colouring

import app.katari.image.enhancement.api.preset.ImageColouring
import app.katari.model.image.ModelImage
import app.katari.model.image.readPixels
import app.katari.model.image.release

/**
 * Tells grey images from colour ones on a small decode of the whole image. Scans of grey pages carry faint tints and
 * JPEG colour noise, so a pixel counts as coloured only when its channels differ by more than [CHROMA], and the image
 * as colour only when more than [COLOURED_SHARE] of its pixels are.
 */
internal suspend fun ModelImage.colouring(): ImageColouring {
    val longest = maxOf(size.width, size.height)
    var sampleSize = 1
    while (longest / (sampleSize * 2) >= SAMPLED_EDGE) sampleSize *= 2
    val bitmap = decodeRegion(size.bounds, sampleSize)
    val pixels = try {
        bitmap.readPixels()
    } finally {
        bitmap.release()
    }
    val coloured = pixels.values.count { pixel ->
        val red = (pixel shr 16) and 0xFF
        val green = (pixel shr 8) and 0xFF
        val blue = pixel and 0xFF
        maxOf(red, green, blue) - minOf(red, green, blue) > CHROMA
    }
    return if (coloured > pixels.values.size * COLOURED_SHARE) ImageColouring.Colour else ImageColouring.Grey
}

private const val SAMPLED_EDGE = 256
private const val CHROMA = 40
private const val COLOURED_SHARE = 0.01
