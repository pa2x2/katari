package app.katari.core.image.animation

import androidx.compose.ui.unit.IntSize
import app.katari.core.image.PlatformBitmap
import app.katari.core.image.progressive.ProgressiveDecodeUpdate
import app.katari.core.image.progressive.ProgressiveDecoder
import app.katari.core.image.progressive.ProgressiveImageDecodeOptions
import app.katari.core.image.progressive.ProgressiveImageMetadata
import app.katari.core.image.progressive.openProgressiveDecoder
import app.katari.core.image.release
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Plays an animated image from its encoded [bytes]. Frames are decoded as they fall due, from a chunk of bytes at a
 * time, instead of all being held at once, and each loop starts over from the bytes. [options] bound each frame's
 * size.
 */
class AnimatedImagePlayback(
    private val bytes: ByteArray,
    private val options: ProgressiveImageDecodeOptions = ProgressiveImageDecodeOptions(),
) {
    /**
     * The animation's size in its own pixels, as its header gives it; null when the bytes hold no image this playback
     * can show. The region decoder can't stand in for this: it reads no GIF.
     */
    suspend fun size(): IntSize? = withContext(Dispatchers.Default) {
        openProgressiveDecoder(options).use { decoder -> readSize(Feed(decoder)) }
    }

    /**
     * Shows each frame through [show] for its duration, as often as the image loops, until the caller is cancelled. A
     * frame stays valid until two more have been shown, so a screen still drawing it doesn't draw freed pixels; the
     * frames still shown when playback ends are left to the garbage collector. Returns false when the bytes held no
     * frame to show.
     */
    suspend fun play(show: (PlatformBitmap) -> Unit): Boolean = withContext(Dispatchers.Default) { playLoops(show) }

    private fun readSize(feed: Feed): IntSize? {
        while (true) {
            when (val update = feed.next()) {
                is ProgressiveDecodeUpdate.MetadataAvailable -> return update.metadata.size
                is ProgressiveDecodeUpdate.Complete -> return update.metadata.size
                is ProgressiveDecodeUpdate.StillImageAvailable -> update.pixels.release()
                is ProgressiveDecodeUpdate.AnimationFrameAvailable -> update.pixels.release()
                is ProgressiveDecodeUpdate.FormatDetected -> Unit
                is ProgressiveDecodeUpdate.Unsupported,
                is ProgressiveDecodeUpdate.Error,
                null,
                -> return null
            }
        }
    }

    private suspend fun playLoops(show: (PlatformBitmap) -> Unit): Boolean {
        val shown = ArrayDeque<PlatformBitmap>()
        var plays = 0
        while (true) {
            val outcome = openProgressiveDecoder(options).use { decoder ->
                playOnce(Feed(decoder)) { frame, durationMillis ->
                    show(frame)
                    shown.addLast(frame)
                    while (shown.size > VALID_FRAMES) shown.removeFirst().release()
                    delay(durationMillis)
                }
            }
            plays++
            when (outcome) {
                is PlayOutcome.Played -> {
                    val loopCount = outcome.loopCount
                    if (loopCount != 0 && plays >= (loopCount ?: 1)) return true
                }
                PlayOutcome.Failed -> return plays > 1 || shown.isNotEmpty()
            }
        }
    }

    private suspend fun playOnce(
        feed: Feed,
        frame: suspend (PlatformBitmap, durationMillis: Long) -> Unit,
    ): PlayOutcome {
        while (true) {
            when (val update = feed.next()) {
                is ProgressiveDecodeUpdate.AnimationFrameAvailable -> frame(update.pixels, frameDuration(update))
                // A still image shows its last decoded state, which the next update replaces
                is ProgressiveDecodeUpdate.StillImageAvailable -> frame(update.pixels, 0)
                is ProgressiveDecodeUpdate.Complete -> return PlayOutcome.Played(update.metadata.loopCount)
                is ProgressiveDecodeUpdate.Unsupported,
                is ProgressiveDecodeUpdate.Error,
                null,
                -> return PlayOutcome.Failed
                is ProgressiveDecodeUpdate.FormatDetected,
                is ProgressiveDecodeUpdate.MetadataAvailable,
                -> Unit
            }
        }
    }

    private inner class Feed(private val decoder: ProgressiveDecoder) {
        private var appended = 0

        /** The decoder's next update, fed a chunk of the bytes whenever it asks for more; null once it has none. */
        fun next(): ProgressiveDecodeUpdate? {
            while (true) {
                decoder.pollUpdate()?.let { return it }
                if (appended == bytes.size) return null
                val length = minOf(CHUNK_BYTES, bytes.size - appended)
                decoder.append(bytes, appended, length)
                appended += length
                if (appended == bytes.size) decoder.finish()
            }
        }
    }

    private sealed interface PlayOutcome {
        /** [loopCount] is how often the image asks to be played: 0 for ever, null once. */
        data class Played(val loopCount: Int?) : PlayOutcome

        data object Failed : PlayOutcome
    }
}

private val ProgressiveImageMetadata.size get() = IntSize(width, height)

// Browsers show frames that ask for 10 ms or less for 100 ms, as old GIF encoders wrote 0 meaning "as fast as allowed"
private fun frameDuration(update: ProgressiveDecodeUpdate.AnimationFrameAvailable): Long =
    update.frame.durationMillis.takeIf { it > MINIMUM_HONOURED_FRAME_MILLIS } ?: FAST_FRAME_MILLIS

private const val MINIMUM_HONOURED_FRAME_MILLIS = 10L
private const val FAST_FRAME_MILLIS = 100L

private const val VALID_FRAMES = 3

/** Small enough that one chunk decodes to only a few frames, which the decoder queues until they are polled. */
private const val CHUNK_BYTES = 64 * 1024
