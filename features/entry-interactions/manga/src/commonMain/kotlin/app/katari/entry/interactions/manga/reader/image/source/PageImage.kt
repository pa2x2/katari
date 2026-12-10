package app.katari.entry.interactions.manga.reader.image.source

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.core.image.decode.detectImageType
import app.katari.text.recognition.api.image.ImageContentKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext

/**
 * A reader page's image, ready to draw: [size] is what the viewer lays out, in the image's own pixels. Closed once no
 * longer shown.
 */
internal sealed interface PageImage : AutoCloseable {
    val size: IntSize

    /**
     * A still image, drawn from regions decoded as they come into view. [size] is the image without its borders when
     * they are cropped. Holds the native decoder until [close], until every [share] of it is closed and until every
     * decode under way returns.
     */
    class Still internal constructor(private val decoder: ImageRegionDecoder, bytes: ByteArray) : PageImage {
        override val size = IntSize(decoder.width, decoder.height)

        // Only text features need the file's identity, but the file may leave the page cache before they ask for it,
        // so it is computed from the bytes the image opened with while the page draws, rather than before it opens
        private val hashing = CoroutineScope(Dispatchers.Default)
        private val fileContent = hashing.async { ImageContentKey.sha256(bytes.inputStream()) }

        // The decoder is used by the viewer until it closes the image, by each share and by each decode under way. The
        // last of them frees it, so closing never waits for a decode, which can be a long one for a share.
        private val lock = Any()
        private var closed = false
        private var users = 1

        // The native decoder serves one region at a time
        private val decoding = Any()

        val isClosed: Boolean get() = synchronized(lock) { closed }

        /** [region] of the image divided by [sampleSize]; null once closed or when the region can't be decoded. */
        suspend fun decode(
            region: IntRect,
            sampleSize: Int,
        ): PlatformBitmap? = decodeWhile(region, sampleSize) { !closed }

        /**
         * Lets text features read the image as the viewer shows it, through a decoder that stays open until the share
         * is closed even when the viewer closes the image first; null once the viewer has closed it.
         */
        fun share(): Share? = synchronized(lock) {
            if (closed) return null
            users++
            Share()
        }

        /** Frees the decoder unless a share or a decode under way still uses it. */
        override fun close() = synchronized(lock) {
            if (!closed) {
                closed = true
                release()
            }
        }

        private suspend fun decodeWhile(region: IntRect, sampleSize: Int, open: () -> Boolean): PlatformBitmap? =
            withContext(Dispatchers.Default) {
                val used = synchronized(lock) { open().also { if (it) users++ } }
                if (!used) return@withContext null
                try {
                    synchronized(decoding) { decoder.decode(region, sampleSize) }
                } finally {
                    synchronized(lock) { release() }
                }
            }

        private fun release() {
            users--
            if (users == 0) {
                hashing.cancel()
                decoder.close()
            }
        }

        /**
         * The image as text features read it. [bounds] is the part of the page file shown, in its own pixels: all of
         * it, or what is left once borders are cropped.
         */
        inner class Share : AutoCloseable {
            private var released = false

            val size: IntSize get() = this@Still.size

            val bounds: IntRect get() = decoder.bounds

            /** The page file's SHA-256, waited for while it is still being computed. */
            suspend fun fileContent(): ImageContentKey = this@Still.fileContent.await()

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
    ImageRegionDecoder.open(bytes.inputStream(), cropBorders, displayProfile)?.let { PageImage.Still(it, bytes) }
}

/** Enough of the file for the decoder to tell its format and whether it is animated. */
internal const val TYPE_HEADER_BYTES = 64 * 1024
