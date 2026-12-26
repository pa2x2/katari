package eu.kanade.presentation.entry.activity

import androidx.compose.runtime.Immutable
import tachiyomi.domain.statistics.entry.EntryActivityDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** The chart of when a title was read, from its first active day to its last. Each bar is a day, a week or a month. */
@Immutable
internal data class EntryActivityBars(
    val bars: List<EntryActivityBar>,
    val barsAreMonths: Boolean,
) {
    val busiestIndex: Int = bars.indices.maxBy { bars[it].durationMillis }
}

@Immutable
internal data class EntryActivityBar(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val durationMillis: Long,
)

/**
 * Picks the bars' length by how long the title was read for, so that neither a single month nor a single week stands
 * alone beside empty ones: days up to a month, weeks up to half a year, then months. Only the [MAX_MONTHS] months up
 * to the last active one count, so a title picked up again after years is charted by its recent days.
 *
 * Null when those months hold a single active day, which has nothing to be compared with.
 */
internal fun entryActivityBars(days: List<EntryActivityDay>, firstDayOfWeek: DayOfWeek): EntryActivityBars? {
    val recorded = days.filter { it.durationMillis > 0L }
        .associate { LocalDate.parse(it.localDate) to it.durationMillis }
    val last = recorded.keys.maxOrNull() ?: return null
    val earliest = YearMonth.from(last).minusMonths(MAX_MONTHS - 1L).atDay(1)
    val active = recorded.filterKeys { it >= earliest }
    val first = active.keys.min()
    if (first == last) return null

    val barsAreMonths = last >= first.plusMonths(MAX_MONTHS_BY_WEEK)
    val starts = when {
        last < first.plusMonths(1L) ->
            generateSequence(minOf(first, last.minusDays(MIN_DAYS - 1L))) { it.plusDays(1L) }
        !barsAreMonths ->
            generateSequence(first.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))) { it.plusWeeks(1L) }
        else -> generateSequence(first.withDayOfMonth(1)) { it.plusMonths(1L) }
    }
    val bars = starts.zipWithNext { start, next ->
        val end = next.minusDays(1L)
        EntryActivityBar(start, end, active.filterKeys { it in start..end }.values.sum())
    }
        .takeWhile { it.startDate <= last }
        .toList()
    return EntryActivityBars(bars, barsAreMonths)
}

private const val MAX_MONTHS = 12L
private const val MAX_MONTHS_BY_WEEK = 6L

/** Two or three days alone would stand far apart across the chart. */
private const val MIN_DAYS = 7L
