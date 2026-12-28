package eu.kanade.presentation.more.stats.recap.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import eu.kanade.domain.ui.bestDateTimePattern
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.util.rememberUses24Hours
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.stats.recap.story.ComparedPeriod
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapConsumedCount
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapItems
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapTitle
import tachiyomi.domain.entry.model.formatChapterNumber
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAccessor
import java.util.Locale

/**
 * Locale-aware formats recap pages share, built once per locale.
 *
 * @param is24Hour whether times use the 24-hour clock, as the Time format setting resolves it.
 */
internal class RecapFormats(val locale: Locale, is24Hour: Boolean) {
    private val integer = NumberFormat.getIntegerInstance(locale)
    private val dayMonth = pattern("MMMMd")
    private val weekdayDayMonth = pattern("EEEEMMMMd")
    private val time = pattern(if (is24Hour) "Hmm" else "hmma")

    // A bare 24-hour number, as in "between 11 and 15", doesn't read as a time, so whole hours keep their minutes.
    private val hour = pattern(if (is24Hour) "Hmm" else "ha")
    private val monthYear = pattern("MMMMyyyy")

    fun number(value: Long): String = integer.format(value)

    fun dayMonth(date: TemporalAccessor): String = dayMonth.format(date)

    fun weekdayDayMonth(date: TemporalAccessor): String = weekdayDayMonth.format(date)

    fun time(time: LocalTime): String = this.time.format(time)

    fun hour(hour: Int): String = this.hour.format(LocalTime.of(hour, 0))

    fun month(month: YearMonth): String = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)

    fun shortMonth(month: YearMonth): String = month.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)

    fun narrowMonth(month: YearMonth): String = month.month.getDisplayName(TextStyle.NARROW_STANDALONE, locale)

    fun weekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)

    fun monthYear(month: YearMonth): String = monthYear.format(month)

    private fun pattern(skeleton: String) =
        DateTimeFormatter.ofPattern(bestDateTimePattern(locale, skeleton), locale)
}

@Composable
internal fun rememberRecapFormats(): RecapFormats {
    val locale = LocalLocale.current.platformLocale
    val is24Hour = rememberUses24Hours()
    return remember(locale, is24Hour) { RecapFormats(locale, is24Hour) }
}

/**
 * A period's large total: whole hours, or whole minutes below an hour. Sessions of a few seconds count, so a total can
 * fall short of a minute; it then reads as less than one minute rather than flooring to zero.
 */
internal class RecapTotal(durationMillis: Long) {
    val inHours = durationMillis >= HOUR_MILLIS
    val underMinute = durationMillis in 1L..<MINUTE_MILLIS
    val value = when {
        inHours -> durationMillis / HOUR_MILLIS
        underMinute -> 1L
        else -> durationMillis / MINUTE_MILLIS
    }
}

@Composable
internal fun recapDurationText(durationMillis: Long): String {
    val total = RecapTotal(durationMillis)
    val value = total.value.toInt()
    return when {
        total.underMinute -> stringResource(MR.strings.statistics_recap_less_than_minute)
        total.inHours -> pluralStringResource(MR.plurals.statistics_recap_hours, value, value)
        else -> pluralStringResource(MR.plurals.statistics_recap_minutes, value, value)
    }
}

@Composable
internal fun recapItemsText(items: StatisticsRecapItems): String = when (items) {
    is StatisticsRecapItems.Single -> stringResource(items.label, formatChapterNumber(items.number))
    is StatisticsRecapItems.Range -> stringResource(
        items.label,
        formatChapterNumber(items.first),
        formatChapterNumber(items.last),
    )
}

@Composable
internal fun recapConsumedText(count: StatisticsRecapConsumedCount): String =
    pluralStringResource(count.plural, count.count.toInt(), count.count.toInt())

/** What titles of [type] are called together, such as "Books". */
@Composable
internal fun recapTypeTitles(type: EntryType): String = stringResource(type.entryTypePresentation().titlesLabel)

/** A title's name for the middle of a sentence, where one that runs on for lines would bury the rest. */
internal fun StatisticsRecapTitle.nameInSentence(): String {
    if (title.length <= NAME_IN_SENTENCE) return title
    val cut = title.take(NAME_IN_SENTENCE)
    return cut.substringBeforeLast(' ').trimEnd(' ', ',', ':', ';', '-') + "…"
}

@Composable
internal fun recapComparedPeriodText(period: ComparedPeriod, formats: RecapFormats): String = when (period) {
    is ComparedPeriod.Year -> period.year.toString()
    is ComparedPeriod.Month -> formats.month(period.month)
}

internal const val HOUR_MILLIS = 3_600_000L
internal const val MINUTE_MILLIS = 60_000L
private const val NAME_IN_SENTENCE = 60
