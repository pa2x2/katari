package app.katari.entry.interactions.manga.reader.image.enhancement

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.PlatformBitmap
import app.katari.image.enhancement.api.result.EnhancedImage
import app.katari.image.enhancement.ui.image.EnhancedImageSource

/**
 * An enhanced page drawn in place of the shown one, its bands decoded as the page draws them. [bounds] is the part of
 * the page file the page shows, which the enhanced image covers [scale] times over; [displayProfile] is the screen's
 * ICC profile, which the bands' pixels are converted to as they were not when enhanced.
 */
internal class EnhancedPageSource(
    image: EnhancedImage,
    private val bounds: IntRect,
    displayProfile: ByteArray?,
) : AutoCloseable {
    val scale: Int = image.scale

    private val source = EnhancedImageSource(image, displayProfile)

    /**
     * [region] of the shown page, in its own pixels, from the enhanced image divided by [sampleSize]; null once closed
     * or when a band can't be decoded.
     */
    fun decode(region: IntRect, sampleSize: Int): PlatformBitmap? = source.decode(
        IntRect(
            (bounds.left + region.left) * scale,
            (bounds.top + region.top) * scale,
            (bounds.left + region.right) * scale,
            (bounds.top + region.bottom) * scale,
        ),
        sampleSize,
    )

    override fun close() = source.close()
}
