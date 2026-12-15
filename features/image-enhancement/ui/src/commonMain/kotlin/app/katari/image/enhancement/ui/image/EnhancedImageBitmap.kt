package app.katari.image.enhancement.ui.image

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntRect
import app.katari.core.image.asImageBitmap
import app.katari.image.enhancement.api.result.EnhancedImage

/**
 * The whole of this image in one bitmap, halved until it holds at most [maxPixels]; null when a band can't be read.
 * Reads on the calling thread.
 */
fun EnhancedImage.decodeWhole(maxPixels: Long): ImageBitmap? = EnhancedImageSource(this, displayProfile = null).use {
    var sampleSize = 1
    while (size.width.toLong() / sampleSize * (size.height / sampleSize) > maxPixels) sampleSize *= 2
    it.decode(IntRect(0, 0, size.width, size.height), sampleSize)?.asImageBitmap()
}
