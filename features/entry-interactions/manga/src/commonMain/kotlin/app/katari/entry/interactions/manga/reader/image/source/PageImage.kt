package app.katari.entry.interactions.manga.reader.image.source

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.core.image.decode.detectImageType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.toByteString
import java.security.MessageDigest

/**
 * A reader page's image, ready to draw: [size] is what the viewer lays out, in the image's own pixels. Closed once no
 * longer shown.
 */
internal sealed interface PageImage : AutoCloseable {
    val size: IntSize

    /**
     * A still image, drawn from regions decoded as they come into view. [size] is the image without its borders when
     * they are cropped. [fileHash] is the SHA-256 of the page file, in hex. Holds the native decoder until [close] and
     * until every [share] of it is closed.
     */
    class Still internal constructor(private val decoder: ImageRegionDecoder, val fileHash: String) : PageImage {
        override val size = IntSize(decoder.width, decoder.height)

        /** The part of the page file shown, in its own pixels: all of it, or what is left once borders are cropped. */
        val bounds: IntRect get() = decoder.bounds

        // The native decoder serves one region at a time and must not be closed during a decode
        private val lock = Any()
        private var closed = false
        private var holders = 1

        val isClosed: Boolean get() = synchronized(lock) { closed }

        /** [region] of the image divided by [sampleSize]; null once closed or when the region can't be decoded. */
        suspend fun decode(
            region: IntRect,
            sampleSize: Int,
        ): PlatformBitmap? = decodeWhile(region, sampleSize) { !closed }

        /**
         * Lets text features read the image as the viewer shows it, through a decoder that stays open until the share
         * is closed even when the viewer closes the image first; null once the decoder is freed.
         */
        fun share(): Share? = synchronized(lock) {
            if (holders == 0) return null
            holders++
            Share()
        }

        /** Waits for a decode in progress, which takes a few milliseconds, then frees the decoder unless shared. */
        override fun close() = synchronized(lock) {
            if (!closed) {
                closed = true
                release()
            }
        }

        private suspend fun decodeWhile(region: IntRect, sampleSize: Int, open: () -> Boolean): PlatformBitmap? =
            withContext(Dispatchers.Default) {
                synchronized(lock) { if (open()) decoder.decode(region, sampleSize) else null }
            }

        private fun release() {
            holders--
            if (holders == 0) decoder.close()
        }

        inner class Share : AutoCloseable {
            private var released = false

            val image: Still get() = this@Still

            /** [region] of the image divided by [sampleSize]; null once closed or when the region can't be decoded. */
            suspend fun decode(region: IntRect, sampleSize: Int): PlatformBitmap? =
                decodeWhile(region, sampleSize) { !released }

            override fun close() = synchronized(lock) {
                if (!released) {
                    released = true
                    release()
                }
            }
        }
    }

    /** An animated image, played from its encoded [bytes]; borders are not cropped from animations. */
    class Animated internal constructor(val bytes: ByteArray, override val size: IntSize) : PageImage {
        // Playback decodes from the bytes and frees its own frames
        override fun close() = Unit
    }
}

/**
 * Opens a page's encoded image [bytes], or returns null for content the decoder can't read. [cropBorders] removes the
 * plain borders of a still image; [displayProfile] is the ICC profile of the screen, which pixels are converted to.
 */
internal suspend fun openPageImage(bytes: ByteArray, cropBorders: Boolean, displayProfile: ByteArray?): PageImage? =
    withContext(Dispatchers.Default) {
        val isAnimated = detectImageType(bytes.copyOf(minOf(bytes.size, TYPE_HEADER_BYTES)))?.isAnimated == true
        if (isAnimated) {
            val decoder = ImageRegionDecoder.open(bytes.inputStream()) ?: return@withContext null
            val size = IntSize(decoder.width, decoder.height)
            decoder.close()
            PageImage.Animated(bytes, size)
        } else {
            openStillImage(bytes, cropBorders, displayProfile)
        }
    }

/**
 * Opens [bytes] as a still image, animated or not, or returns null for content the decoder can't read. [cropBorders]
 * removes its plain borders; [displayProfile] is an ICC profile its pixels are converted to.
 */
internal suspend fun openStillImage(
    bytes: ByteArray,
    cropBorders: Boolean,
    displayProfile: ByteArray?,
): PageImage.Still? = withContext(Dispatchers.Default) {
    val fileHash = MessageDigest.getInstance("SHA-256").digest(bytes).toByteString().hex()
    ImageRegionDecoder.open(bytes.inputStream(), cropBorders, displayProfile)?.let { PageImage.Still(it, fileHash) }
}

/** Enough of the file for the decoder to tell its format and whether it is animated. */
internal const val TYPE_HEADER_BYTES = 64 * 1024
