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
 * animations would stretch with the system animator scale, but entrances are timed against a page's fixed length, so
 * the recap keeps its own pace; only where the system asks for less motion does it stand still, entrances finished.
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
    /** Milliseconds the page has been open, not counting pauses. */
    var pageMillis by mutableLongStateOf(0L)
        private set

    /** Whether the turn and the entrance are over early, because the person moved on or motion is reduced. */
    var entranceSkipped by mutableStateOf(still)
        private set

    /** Milliseconds of the page's entrance; negative while it waits for the turn. */
    val entranceMillis: Long get() = pageMillis - if (turnsIn) TURN_LEAD_MILLIS else 0L

    /** Milliseconds for motion that goes on as long as the page is open. Stays at 0 when [still]. */
    val ambientMillis: Long get() = if (still) 0L else pageMillis

    /** How far the page has been turned in, from 0 to 1. */
    val turned: Float
        get() = when {
            !turnsIn || entranceSkipped -> 1f
            else -> TurnEasing.transform((pageMillis / TURN_MILLIS).coerceIn(0f, 1f))
        }

    val isEntering: Boolean get() = !entranceSkipped && (turned < 1f || entranceMillis < entranceEnd)

    private var entranceEnd = 0L

    // Page time not yet counted: slowed down, a frame can last less than a millisecond of the story.
    private var pendingNanos = 0.0

    fun advance(frameNanos: Long) {
        pendingNanos += frameNanos / slowdown
        val millis = (pendingNanos / NANOS_PER_MILLI).toLong()
        pendingNanos -= millis * NANOS_PER_MILLI
        pageMillis += millis
    }

    /** Counts a part of the entrance that ends at [millis] towards [isEntering]. */
    fun expectEntranceUntil(millis: Long) {
        entranceEnd = maxOf(entranceEnd, millis)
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
private val TurnEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)

internal val LocalRecapClock = staticCompositionLocalOf { RecapClock.Still }
