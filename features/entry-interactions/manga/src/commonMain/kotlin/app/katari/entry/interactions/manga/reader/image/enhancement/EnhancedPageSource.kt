package app.katari.entry.interactions.manga.reader.image.enhancement

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.core.image.release
import app.katari.core.image.stackedBitmap
import app.katari.image.enhancement.api.result.EnhancedImage

/**
 * An enhanced page drawn in place of the shown one, its bands decoded as the page draws them. [bounds] is the part of
 * the page file the page shows, which the enhanced image covers [scale] times over; [displayProfile] is the screen's
 * ICC profile, which the bands' pixels are converted to as they were not when enhanced.
 */
internal class EnhancedPageSource(
    private val image: EnhancedImage,
    private val bounds: IntRect,
    private val displayProfile: ByteArray?,
) : AutoCloseable {
    val scale: Int = image.scale

    private val decoders = arrayOfNulls<ImageRegionDecoder>(image.bands.size)
    private var closed = false

    /**
     * [region] of the shown page, in its own pixels, from the enhanced image divided by [sampleSize]; null once closed
     * or when a band can't be decoded.
     */
    @Synchronized
    fun decode(region: IntRect, sampleSize: Int): PlatformBitmap? {
        if (closed) return null
        val left = (bounds.left + region.left) * scale
        val top = (bounds.top + region.top) * scale
        val right = (bounds.left + region.right) * scale
        val bottom = (bounds.top + region.bottom) * scale
        val parts = mutableListOf<PlatformBitmap>()
        try {
            image.bands.forEachIndexed { index, band ->
                val bandBottom = band.top + band.height
                if (band.top >= bottom || bandBottom <= top) return@forEachIndexed
                val rows = IntRect(left, maxOf(top, band.top) - band.top, right, minOf(bottom, bandBottom) - band.top)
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

    private fun decoder(index: Int): ImageRegionDecoder? = decoders[index]
        ?: ImageRegionDecoder.open(image.bands[index].open(), displayProfile = displayProfile)?.also {
            decoders[index] = it
        }
}
