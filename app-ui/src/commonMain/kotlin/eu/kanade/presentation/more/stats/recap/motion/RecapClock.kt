package eu.kanade.presentation.more.stats.recap.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The time one page of a recap follows from when it's turned to, advanced by the story player from frame times. Compose
 * animations would stretch with the system animator scale, but a page's length is timed against its entrance, so the
 * recap keeps its own pace; only where the system asks for less motion does it stand still, entrances finished.
 *
 * @param still whether the system asks for less motion.
 * @param slowdown how many times slower than real time the story plays; see [recapSlowdown].
 * @param turnsIn whether the page is turned in over another. Its entrance then waits until enough of it can be seen.
 */
@Stable
internal class RecapClock(
    val still: Boolean,
    private val slowdown: Float = 1f,
    private val turnsIn: Boolean = false,
) {
    private val lead = if (turnsIn) TURN_LEAD_MILLIS else 0L

    /** Milliseconds the page has been open, not counting pauses. */
    var pageMillis by mutableLongStateOf(0L)
        private set

    /** Whether the turn and the entrance are over early, because the person moved on or motion is reduced. */
    var entranceSkipped by mutableStateOf(still)
        private set

    /** Milliseconds of the page's entrance; negative while it waits for the turn. */
    val entranceMillis: Long get() = pageMillis - lead

    /** Milliseconds for motion that goes on as long as the page is open. Stays at 0 when [still]. */
    val ambientMillis: Long get() = if (still) 0L else pageMillis

    /** How far the page has been turned in, from 0 to 1. */
    val turned: Float
        get() = when {
            !turnsIn || entranceSkipped -> 1f
            else -> TurnEasing.transform((pageMillis / TURN_MILLIS).coerceIn(0f, 1f))
        }

    /** How much of its time the page has been open for, from 0 to 1, when the story moves on. */
    val progress: Float get() = (pageMillis.toFloat() / lengthMillis).coerceAtMost(1f)

    /**
     * How long the page stays: until its entrance has been over for a moment or its words can be read, whichever is
     * later. The words are there from the start, so they are read while the entrance plays.
     */
    private val lengthMillis: Long
        get() = (
            lead + maxOf(
                entranceEnd + LANDED_MILLIS,
                words * WORD_MILLIS,
            )
            ).coerceIn(SHORTEST_MILLIS, LONGEST_MILLIS)

    private var entranceEnd = 0L
    private var words = 0

    // Page time not yet counted: slowed down, a frame can last less than a millisecond of the story.
    private var pendingNanos = 0.0

    fun advance(frameNanos: Long) {
        pendingNanos += frameNanos / slowdown
        val millis = (pendingNanos / NANOS_PER_MILLI).toLong()
        pendingNanos -= millis * NANOS_PER_MILLI
        pageMillis += millis
    }

    /** Counts a part of the entrance that ends at [millis] towards the page's length. */
    fun expectEntranceUntil(millis: Long) {
        entranceEnd = maxOf(entranceEnd, millis)
    }

    /** Counts [count] words more to read on the page, or fewer when they leave it. */
    fun expectWords(count: Int) {
        words += count
    }

    fun skipEntrance() {
        entranceSkipped = true
    }

    companion object {
        /** For a page shown outside a story: finished and still. */
        val Still = RecapClock(still = true)
    }
}

private const val NANOS_PER_MILLI = 1_000_000.0
private const val TURN_MILLIS = 560f
private const val TURN_LEAD_MILLIS = 300L

/** How long a page stays after its entrance has landed. */
private const val LANDED_MILLIS = 2_000L

/** A word at 4.5 a second, an adult's usual pace for easy text. */
private const val WORD_MILLIS = 222L
private const val SHORTEST_MILLIS = 4_000L
private const val LONGEST_MILLIS = 6_500L
private val TurnEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)

internal val LocalRecapClock = staticCompositionLocalOf { RecapClock.Still }
