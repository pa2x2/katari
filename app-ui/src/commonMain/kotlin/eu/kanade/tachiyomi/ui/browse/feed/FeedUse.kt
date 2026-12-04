package eu.kanade.tachiyomi.ui.browse.feed

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlin.time.TimeSource

/**
 * When the person last used a tab's feeds, so that a position or feed another device moved to waits rather than
 * moving the feed under them: it applies once they have left the feeds alone for [IDLE_MILLIS]. A press, a click, a
 * wheel turn or a scroll is a use; so is the whole time a [hold] lasts, such as the immersive view open in the
 * foreground, where clips play.
 *
 * [now] is milliseconds on a clock that only moves forward.
 */
class FeedUse(val now: () -> Long = MonotonicMillis) {
    private val lastUsedAt = MutableStateFlow<Long?>(null)
    private val holds = MutableStateFlow(0)

    fun used() {
        lastUsedAt.value = now()
    }

    /** Counts as use until the returned function ends it, which is a use at that moment too. */
    fun hold(): () -> Unit {
        holds.update { it + 1 }
        var released = false
        return {
            if (!released) {
                released = true
                used()
                holds.update { it - 1 }
            }
        }
    }

    /** Whether the feeds were used at or after [time], a time of [now], or are held now. */
    fun usedSince(time: Long): Boolean = holds.value > 0 || (lastUsedAt.value ?: return false) >= time

    /** Returns once nothing holds the feeds and they have not been used for [IDLE_MILLIS]. */
    suspend fun awaitIdle() {
        while (true) {
            if (holds.value > 0) {
                holds.first { it == 0 }
                continue
            }
            val lastUse = lastUsedAt.value ?: return
            val left = lastUse + IDLE_MILLIS - now()
            if (left <= 0) return
            delay(left)
        }
    }

    companion object {
        const val IDLE_MILLIS = 60_000L

        private val MonotonicMillis: () -> Long = TimeSource.Monotonic.markNow().let { start ->
            { start.elapsedNow().inWholeMilliseconds }
        }
    }
}
