package eu.kanade.presentation.more.stats.components

import eu.kanade.domain.ui.bestDateTimePattern
import tachiyomi.i18n.locale.formatLocale
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A day such as "Sep 28", with its year only when [withYear]. */
internal fun formatStatisticsDay(date: LocalDate, withYear: Boolean): String {
    val locale = formatLocale()
    return DateTimeFormatter.ofPattern(bestDateTimePattern(locale, daySkeleton(withYear)), locale).format(date)
}

/** The days from [start] to [endInclusive], such as "Sep 15 – 21", with the year only when [withYear]. */
internal fun formatStatisticsDays(start: LocalDate, endInclusive: LocalDate, withYear: Boolean): String =
    formatDateInterval(daySkeleton(withYear), formatLocale(), start.startMillis(), endInclusive.startMillis())

/** Both dates by the fields in [skeleton], with what they share written once, which java.time can't do and ICU can. */
internal expect fun formatDateInterval(skeleton: String, locale: Locale, startMillis: Long, endMillis: Long): String

private fun daySkeleton(withYear: Boolean): String = if (withYear) "yMMMd" else "MMMd"

private fun LocalDate.startMillis(): Long = atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
