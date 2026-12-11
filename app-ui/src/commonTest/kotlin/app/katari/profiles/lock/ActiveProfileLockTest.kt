package app.katari.profiles.lock

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class ActiveProfileLockTest {

    @Test
    fun `time away counts while the device sleeps, and a return within the limit keeps the profile open`() = runTest {
        val clock = object : Clock {
            var now = Instant.fromEpochSeconds(1_800_000_000)

            override fun now() = now
        }
        val isAway = MutableStateFlow(false)
        var held = false
        backgroundScope.launch {
            holdAfterAbsence(isAway, idleLimit = {
                5.minutes.takeUnless { held }
            }, clock = clock, hold = { held = true })
        }
        runCurrent()

        fun awayFor(awake: Duration, asleep: Duration) {
            isAway.value = true
            runCurrent()
            advanceTimeBy(awake)
            clock.now += awake + asleep
            isAway.value = false
            runCurrent()
        }

        awayFor(awake = 4.minutes, asleep = Duration.ZERO)
        held shouldBe false

        // The wait doesn't run while the device sleeps, so only the clock tells the time away
        awayFor(awake = 1.minutes, asleep = 2.hours)
        held shouldBe true
    }
}
