package eu.kanade.presentation.more.stats.components

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** Coarse time of day used to describe when someone usually reads or watches. */
internal enum class StatisticsPartOfDay(val mostlyLabel: StringResource) {
    MORNING(MR.strings.statistics_mostly_mornings),
    AFTERNOON(MR.strings.statistics_mostly_afternoons),
    EVENING(MR.strings.statistics_mostly_evenings),
    NIGHT(MR.strings.statistics_mostly_nights),
    ;

    companion object {
        fun of(hour: Int): StatisticsPartOfDay = when (hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..21 -> EVENING
            else -> NIGHT
        }
    }
}

/**
 * The hour that stands for when time is usually spent: the busiest hour of the busiest [USUAL_SPAN_HOURS] hours in a
 * row, wrapping past midnight. A run of hours rather than summed parts of the day, so a peak that straddles the edge
 * between two parts is not split in half and outweighed by a flatter part.
 */
internal fun usualHour(hourlyDurationMillis: List<Long>): Int? {
    val busiest = hourlyDurationMillis.indices
        .map { start -> (start until start + USUAL_SPAN_HOURS).map { it % hourlyDurationMillis.size } }
        .maxByOrNull { hours -> hours.sumOf { hourlyDurationMillis[it] } }
        ?: return null
    return peakHour(hourlyDurationMillis.mapIndexed { hour, duration -> if (hour in busiest) duration else 0L })
}

fun peakHour(hourlyDurationMillis: List<Long>): Int? = hourlyDurationMillis.indices
    .filter { hourlyDurationMillis[it] > 0L }
    .maxByOrNull { hourlyDurationMillis[it] }

private const val USUAL_SPAN_HOURS = 3
