package eu.kanade.tachiyomi.ui.stats

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Today's local date, emitted again once the day changes, so a screen kept open past midnight moves to the new day.
 *
 * Waits are capped at a minute rather than set for midnight: coroutine delays run on a monotonic clock that stops
 * while the device sleeps and ignores clock and time zone changes, so a single wait for midnight can end hours late.
 */
fun localToday(): Flow<LocalDate> = flow {
    while (true) {
        val now = ZonedDateTime.now()
        emit(now.toLocalDate())
        val untilMidnight = Duration.between(now, now.toLocalDate().plusDays(1L).atStartOfDay(now.zone))
        delay(untilMidnight.toMillis().coerceIn(1L, RECHECK_MILLIS))
    }
}.distinctUntilChanged()

private const val RECHECK_MILLIS = 60_000L
