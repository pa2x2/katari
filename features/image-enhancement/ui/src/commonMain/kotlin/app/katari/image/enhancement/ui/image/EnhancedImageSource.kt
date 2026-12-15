package app.katari.image.enhancement.ui.image

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.core.image.release
import app.katari.core.image.stackedBitmap
import app.katari.image.enhancement.api.result.EnhancedImage
import java.io.IOException

/**
 * [image] decoded part by part, each band only once a part reaches it. [displayProfile] is the screen's ICC profile,
 * which the bands' pixels are converted to as they were not when enhanced.
 */
class EnhancedImageSource(
    private val image: EnhancedImage,
    private val displayProfile: ByteArray?,
) : AutoCloseable {
    private val decoders = arrayOfNulls<ImageRegionDecoder>(image.bands.size)
    private var closed = false

    /**
     * [region] of the enhanced image divided by [sampleSize]; null once closed or when a band can't be read or decoded.
     */
    @Synchronized
    fun decode(region: IntRect, sampleSize: Int): PlatformBitmap? {
        if (closed) return null
        val parts = mutableListOf<PlatformBitmap>()
        try {
            image.bands.forEachIndexed { index, band ->
                val bandBottom = band.top + band.height
                if (band.top >= region.bottom || bandBottom <= region.top) return@forEachIndexed
                val rows = IntRect(
                    region.left,
                    maxOf(region.top, band.top) - band.top,
                    region.right,
                    minOf(region.bottom, bandBottom) - band.top,
                )
                parts += decoder(index)?.decode(rows, sampleSize) ?: return null
            }
            return when (parts.size) {
                0 -> null
                1 -> parts.single().also { parts.clear() }
                else -> stackedBitmap(parts)
            }
        } finally {
            parts.forEach { it.release() }
        }
    }

    @Synchronized
    override fun close() {
        closed = true
        decoders.forEachIndexed { index, decoder ->
            decoder?.close()
            decoders[index] = null
        }
    }

    // A band opens its stored file only when first drawn, and the cache may have removed it by then
    private fun decoder(index: Int): ImageRegionDecoder? = decoders[index] ?: try {
        ImageRegionDecoder.open(image.bands[index].open(), displayProfile = displayProfile)?.also {
            decoders[index] = it
        }
    } catch (_: IOException) {
        null
    }
}
