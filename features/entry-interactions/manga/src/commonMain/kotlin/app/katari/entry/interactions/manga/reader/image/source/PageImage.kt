package app.katari.entry.interactions.manga.reader.image.source

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.animation.AnimatedImagePlayback
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.core.image.decode.detectImageType
import app.katari.core.image.release
import app.katari.entry.interactions.manga.reader.image.enhancement.EnhancedPageSource
import app.katari.entry.interactions.manga.reader.image.memory.releaseInBackground
import app.katari.model.image.ImageContentKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * A reader page's image, ready to draw: [size] is what the viewer lays out, in the image's own pixels. Closed once no
 * longer shown.
 */
internal sealed interface PageImage : AutoCloseable {
    val size: IntSize

    /** The whole page file's size, borders included, in its own pixels. */
    val fileSize: IntSize

    /** The part of the page file shown, in its own pixels: all of it, or what is left once borders are cropped. */
    val bounds: IntRect

    /**
     * A still image, drawn from regions decoded as they come into view. [size] is the image without its borders when
     * they are cropped. Holds the native decoder until [close], until every [share] of it is closed and until every
     * decode under way returns, and the decode it [opened] with until its first render takes it or it closes.
     */
    class Still internal constructor(
        private val decoder: ImageRegionDecoder,
        private val bytes: ByteArray,
        override val bounds: IntRect,
        opened: OpeningDecode?,
    ) : PageImage {
        override val size = bounds.size
        override val fileSize = IntSize(decoder.width, decoder.height)

        private val shownVersion = MutableStateFlow(Version.File)

        /** The version drawing reads: the page file's own until an enhanced version is shown. */
        val version: StateFlow<Version> = shownVersion.asStateFlow()

        private var enhanced: EnhancedPageSource? = null

        // Only text features and enhancement need the file's identity, but the file may leave the page cache before
        // they ask for it, so it is computed from the bytes the image opened with while the page draws, rather than
        // before it opens
        private val hashing = CoroutineScope(Dispatchers.Default)
        private val fileContent = hashing.async { ImageContentKey.sha256(bytes.inputStream()) }

        // The decoder is used by the viewer until it closes the image, by each share and by each decode under way. The
        // last of them frees it, so closing never waits for a decode, which can be a long one for a share.
        private val lock = Any()
        private var closed = false
        private var users = 1
        private var opened = opened

        // The native decoder serves one region at a time
        private val decoding = Any()

        val isClosed: Boolean get() = synchronized(lock) { closed }

        /**
         * [region] of the image's [version], divided by [sampleSize]; null once closed, when that version isn't shown
         * any more, or when the region can't be decoded. Only drawing asks for an enhanced version: everything else
         * reads the page file's own pixels.
         */
        suspend fun decode(
            region: IntRect,
            sampleSize: Int,
            version: Version = Version.File,
        ): PlatformBitmap? = decodeWhile(region, sampleSize, version) { !closed }

        /**
         * What [read] makes of the decode the image opened with, or null when there is none, as once the first render
         * has taken it.
         */
        fun <T> readOpened(read: (OpeningDecode) -> T): T? = synchronized(lock) { opened?.let(read) }

        /** Takes the decode the image opened with, which the caller frees from then on; null when there is none. */
        fun takeOpened(): OpeningDecode? = synchronized(lock) { opened.also { opened = null } }

        /** The page file opened whole and as it is, for models to read; null when it can't be decoded. */
        suspend fun openFile(): ImageRegionDecoder? =
            withContext(Dispatchers.Default) { ImageRegionDecoder.open(bytes.inputStream()) }

        /** The page file's SHA-256, waited for while it is still being computed. */
        suspend fun fileContent(): ImageContentKey = fileContent.await()

        /** Draws the image from [source] from now on, unless it is closed already; [source] is the image's after this. */
        fun showEnhanced(source: EnhancedPageSource) {
            val shown = synchronized(lock) {
                if (closed) return@synchronized false
                enhanced?.close()
                enhanced = source
                true
            }
            if (shown) shownVersion.value = Version(source.scale, enhanced = true) else source.close()
        }

        // An enhanced version that can't be read any more, as when the cache removed its file, gives way to the page
        // file's own pixels rather than leaving the page blank
        private fun drop(source: EnhancedPageSource) {
            val dropped = synchronized(lock) {
                if (enhanced !== source) return@synchronized false
                enhanced = null
                true
            }
            if (!dropped) return
            source.close()
            shownVersion.value = Version.File
        }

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
                takeOpened()?.let { releaseInBackground { it.pixels.release() } }
                release()
            }
        }

        private suspend fun decodeWhile(
            region: IntRect,
            sampleSize: Int,
            version: Version,
            open: () -> Boolean,
        ): PlatformBitmap? = withContext(Dispatchers.Default) {
            val source = synchronized(lock) {
                if (!open()) return@withContext null
                users++
                enhanced
            }
            try {
                when {
                    !version.enhanced -> synchronized(decoding) {
                        decoder.decode(region.translate(bounds.topLeft), sampleSize)
                    }
                    source?.scale == version.density ->
                        source.decode(region, sampleSize).also { if (it == null) drop(source) }
                    else -> null
                }
            } finally {
                synchronized(lock) { release() }
            }
        }

        // The decoder keeps native buffers from its decodes, large once it decoded the whole page, so it is freed away
        // from the thread that closes the image last, mostly the main one
        private fun release() {
            users--
            if (users == 0) {
                hashing.cancel()
                val shownEnhanced = enhanced
                releaseInBackground {
                    decoder.close()
                    shownEnhanced?.close()
                }
            }
        }

        /**
         * A version of the image, with [density] pixels per pixel of [size]: the page file's own, or an [enhanced] one,
         * which can have the same density when its model restores rather than enlarges.
         */
        data class Version(val density: Int, val enhanced: Boolean) {
            companion object {
                val File = Version(density = 1, enhanced = false)
            }
        }

        /**
         * The image as text features read it. [bounds] is the part of the page file shown, in its own pixels: all of
         * it, or what is left once borders are cropped.
         */
        inner class Share : AutoCloseable {
            private var released = false

            val size: IntSize get() = this@Still.size

            val bounds: IntRect get() = this@Still.bounds

            /** The page file's SHA-256, waited for while it is still being computed. */
            suspend fun fileContent(): ImageContentKey = this@Still.fileContent()

            /** [region] of the image divided by [sampleSize]; null once closed or when the region can't be decoded. */
            suspend fun decode(region: IntRect, sampleSize: Int): PlatformBitmap? =
                decodeWhile(region, sampleSize, Version.File) { !released }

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
        override val fileSize = size
        override val bounds = IntRect(IntOffset.Zero, size)

        // Playback decodes from the bytes and frees its own frames
        override fun close() = Unit
    }
}

/**
 * Opens a page's encoded image [bytes], or returns null for content the decoder can't read. [displayProfile] is the ICC
 * profile of the screen, which pixels are converted to; [opening] reads a still image's pixels as it opens.
 */
internal suspend fun openPageImage(bytes: ByteArray, displayProfile: ByteArray?, opening: PageOpening?): PageImage? =
    withContext(Dispatchers.Default) {
        if (isAnimatedPage(bytes)) {
            AnimatedImagePlayback(bytes).size()?.let { PageImage.Animated(bytes, it) }
        } else {
            openStillImage(bytes, displayProfile, opening)
        }
    }

/**
 * Opens [bytes] as a still image, animated or not, or returns null for content the decoder can't read.
 * [displayProfile] is an ICC profile its pixels are converted to; [opening] reads its pixels as it opens.
 */
internal suspend fun openStillImage(
    bytes: ByteArray,
    displayProfile: ByteArray?,
    opening: PageOpening?,
): PageImage.Still? = withContext(Dispatchers.Default) {
    val decoder = ImageRegionDecoder.open(bytes.inputStream(), displayProfile) ?: return@withContext null
    val file = IntRect(0, 0, decoder.width, decoder.height)
    val opened = try {
        opening?.decodeWhole(decoder)
    } catch (e: Throwable) {
        decoder.close()
        throw e
    }
    val bounds = if (opening?.cropBorders == true) opened?.contentBounds() ?: file else file
    PageImage.Still(decoder, bytes, bounds, opened)
}

/** Whether the page file [bytes] is an animation, which opens as [PageImage.Animated] and is never enhanced. */
internal fun isAnimatedPage(bytes: ByteArray): Boolean =
    detectImageType(bytes.copyOf(minOf(bytes.size, TYPE_HEADER_BYTES)))?.isAnimated == true

/** Enough of the file for the decoder to tell its format and whether it is animated. */
internal const val TYPE_HEADER_BYTES = 64 * 1024
