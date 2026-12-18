package app.katari.core.image.decode

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.PlatformBitmap
import java.io.InputStream

/**
 * Decodes regions of one encoded image, any of them and as often as asked, at a fraction of their resolution. The
 * native decoder holds the encoded image until [close].
 */
expect class ImageRegionDecoder : AutoCloseable {
    val width: Int

    val height: Int

    /** Decodes [region] divided by [sampleSize], a power of two. Returns null when the region can't be decoded. */
    fun decode(region: IntRect, sampleSize: Int): PlatformBitmap?

    override fun close()

    companion object {
        /**
         * Reads the image's header from [stream], which it consumes and closes, or returns null for content it can't
         * decode. [displayProfile] is an ICC profile the pixels are converted to.
         */
        fun open(stream: InputStream, displayProfile: ByteArray? = null): ImageRegionDecoder?
    }
}
