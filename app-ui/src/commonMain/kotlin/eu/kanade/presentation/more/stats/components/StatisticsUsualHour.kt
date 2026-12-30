package eu.kanade.presentation.more.stats.components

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
