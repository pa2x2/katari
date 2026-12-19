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
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * Plays an animated image from its encoded [bytes]. Frames are decoded one ahead of the frame on screen, from a chunk of
 * bytes at a time, instead of all being held at once, and each loop starts over from the bytes. [options] bound each
 * frame's size.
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
     * Shows each frame through [show] for its duration, as often as the image loops, until the caller is cancelled. The
     * first frame shows at once; later ones only while [visibility] plays, and the frame on screen stays while it
     * doesn't. A frame lasts its duration unless decoding the next one takes longer. A frame stays valid until two more have been shown, so a screen still drawing it doesn't draw freed
     * pixels; the frames still shown or waiting when playback ends are left to the garbage collector. Returns false
     * when the bytes held no frame to show.
     */
    suspend fun play(visibility: AnimationVisibility, show: (PlatformBitmap) -> Unit): Boolean =
        withContext(Dispatchers.Default) { playLoops(visibility, show) }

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

    private suspend fun playLoops(visibility: AnimationVisibility, show: (PlatformBitmap) -> Unit): Boolean {
        val shown = ArrayDeque<PlatformBitmap>()
        // When the frame on screen has shown for its duration; null before the first frame
        var due: TimeSource.Monotonic.ValueTimeMark? = null
        var plays = 0
        while (true) {
            val outcome = openProgressiveDecoder(options).use { decoder ->
                playOnce(Feed(decoder)) { frame, durationMillis ->
                    val shownAt = due?.let { awaitTurn(it, visibility) } ?: TimeSource.Monotonic.markNow()
                    show(frame)
                    due = shownAt + durationMillis.milliseconds
                    shown.addLast(frame)
                    while (shown.size > VALID_FRAMES) shown.removeFirst().release()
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

    /**
     * Waits for the frame on screen to finish at [due] and for [visibility] to play, and returns the time the next frame
     * counts its duration from.
     */
    private suspend fun awaitTurn(
        due: TimeSource.Monotonic.ValueTimeMark,
        visibility: AnimationVisibility,
    ): TimeSource.Monotonic.ValueTimeMark {
        // A frame whose decode ran past its time shows at once and starts the schedule over, rather than the frames
        // after it hurrying to catch up
        if (!due.hasPassedNow()) {
            delay(-due.elapsedNow())
            if (visibility.isPlaying) return due
        }
        visibility.awaitPlaying()
        return TimeSource.Monotonic.markNow()
    }

    private suspend fun playOnce(
        feed: Feed,
        frame: suspend (PlatformBitmap, durationMillis: Long) -> Unit,
    ): PlayOutcome {
        while (true) {
            when (val update = feed.next()) {
                is ProgressiveDecodeUpdate.AnimationFrameAvailable -> frame(update.pixels, update.frame.shownMillis)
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

private const val VALID_FRAMES = 3

/** Small enough that one chunk decodes to only a few frames, which the decoder queues until they are polled. */
private const val CHUNK_BYTES = 64 * 1024
