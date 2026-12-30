package eu.kanade.presentation.util

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class CountdownTest {

    @Test
    fun `a countdown shows every count, whether its ticks come early, on time or late`() {
        val expiresAt = Instant.fromEpochMilliseconds(1_797_363_120_060)
        val lateness = listOf((-400).microseconds, 0.seconds, 300.microseconds, 2.milliseconds)
        var now = expiresAt - 62.seconds
        val shown = mutableListOf<String>()
        repeat(12) { tick ->
            // The dialogs take the time in whole milliseconds.
            shown += (expiresAt.toEpochMilliseconds() - now.toEpochMilliseconds()).milliseconds.toCountdownString()
            val wait = untilNextTick(now, every = 1.seconds, since = expiresAt)
            // A delay lasts at least a millisecond.
            now += wait.coerceAtLeast(1.milliseconds) + lateness[tick % lateness.size]
        }

        val counts = shown.distinct()
        counts shouldBe
            listOf("1:02", "1:01", "1:00", "0:59", "0:58", "0:57", "0:56", "0:55", "0:54", "0:53").take(counts.size)
    }
}
