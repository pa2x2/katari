package eu.kanade.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Today's date, which moves on at midnight while a screen stays open. One clock at the root keeps it for the whole app,
 * so the many rows of a list that show a date don't each run their own.
 */
val LocalCurrentDate = compositionLocalOf { Clock.System.now().localDate() }

@Composable
fun rememberCurrentDate(): LocalDate = rememberFromClock(every = 1.minutes, since = Instant.fromEpochMilliseconds(0)) {
    it.localDate()
}

/**
 * The current time, read again each time another [every] has passed from [since]. Text that says how long ago or how
 * soon a time is gives that time as [since], so it changes as each minute or second of it fills.
 */
@Composable
fun rememberCurrentTime(every: Duration, since: Instant = Instant.fromEpochMilliseconds(0)): Instant =
    rememberFromClock(every, since) { it }

/**
 * What [read] makes of the current time, recomposing only when that changes. The clock stops while the screen is hidden
 * and is read at once when it shows again, since a delay doesn't count the time a device sleeps.
 */
@Composable
private fun <T> rememberFromClock(
    every: Duration,
    since: Instant,
    read: (Instant) -> T,
): T {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var value by remember(every, since) { mutableStateOf(read(Clock.System.now())) }
    LaunchedEffect(lifecycle, every, since) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = Clock.System.now()
                value = read(now)
                val passed = (now - since).inWholeMilliseconds.mod(every.inWholeMilliseconds)
                delay(every - passed.milliseconds)
            }
        }
    }
    return value
}

private fun Instant.localDate(): LocalDate = toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date
