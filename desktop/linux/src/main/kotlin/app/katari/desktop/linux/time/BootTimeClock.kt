package app.katari.desktop.linux.time

import app.katari.ui.automaticcheck.SleepCountingClock
import com.sun.jna.Function

/**
 * Milliseconds since the system booted, counting the time it was suspended. The JVM's own monotonic clock,
 * [System.nanoTime], reads `CLOCK_MONOTONIC`, which stops while the system is suspended.
 */
internal class BootTimeClock : SleepCountingClock {
    private val clockGettime: Function by lazy { Function.getFunction("c", "clock_gettime") }

    override fun elapsedMillis(): Long {
        // struct timespec: seconds and nanoseconds, a 64-bit long each on the 64-bit systems the app runs on
        val timespec = LongArray(2)
        val result = clockGettime.invokeInt(arrayOf(CLOCK_BOOTTIME, timespec))
        check(result == 0) { "clock_gettime failed" }
        return timespec[0] * MILLIS_PER_SECOND + timespec[1] / NANOS_PER_MILLI
    }

    private companion object {
        const val CLOCK_BOOTTIME = 7
        const val MILLIS_PER_SECOND = 1_000L
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
