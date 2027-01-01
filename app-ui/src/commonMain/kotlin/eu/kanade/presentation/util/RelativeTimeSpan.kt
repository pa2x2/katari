package eu.kanade.presentation.util

import androidx.compose.runtime.Composable
import eu.kanade.domain.ui.bestDateTimePattern
import tachiyomi.i18n.*
import tachiyomi.i18n.locale.formatLocale
import tachiyomi.presentation.core.i18n.stringResource
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** How long ago or how soon [epochMillis] is, kept up to date while it shows; "Never" for a time that isn't set. */
@Composable
fun relativeTimeSpanString(epochMillis: Long, abbreviated: Boolean = false): String {
    if (epochMillis <= 0L) return stringResource(MR.strings.relative_time_span_never)
    val now = rememberCurrentTime(every = 1.minutes, since = Instant.fromEpochMilliseconds(epochMillis))
        .toEpochMilliseconds()
    return when {
        // Both ways: next runs are in the future, and a time recorded before the clock was set back is too.
        abs(now - epochMillis) < 1.minutes.inWholeMilliseconds -> stringResource(
            MR.strings.updates_last_update_info_just_now,
        )
        else -> relativeTimeSpan(epochMillis, now, abbreviated)
    }
}

/**
 * [epochMillis] relative to [now] in whole minutes, hours or days, such as "5 minutes ago", "in 3 hours" or
 * "yesterday", and as its date once it is a week or more away. [abbreviated] shortens the units ("5 min. ago") for a
 * label beside other content.
 */
internal fun relativeTimeSpan(epochMillis: Long, now: Long, abbreviated: Boolean): String {
    val locale = formatLocale()
    val words = relativeTimeWords(locale, abbreviated)
    val span = (epochMillis - now).milliseconds
    val past = span.isNegative()
    val zone = ZoneId.systemDefault()
    val day = java.time.Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
    val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    // Calendar days, so the evening before is "yesterday"
    val days = abs(ChronoUnit.DAYS.between(today, day))
    return when {
        span.absoluteValue < 1.hours -> words.minutes(span.absoluteValue.inWholeMinutes, past)
        span.absoluteValue < 1.days -> words.hours(span.absoluteValue.inWholeHours, past)
        days == 1L -> words.nextDay(past)
        days < 7L -> words.days(days, past)
        else -> DateTimeFormatter.ofPattern(bestDateTimePattern(locale, "yMMMd"), locale).format(day)
    }
}

/** A locale's ways to say how far a time is from now, back when `past` and ahead otherwise. */
internal interface RelativeTimeWords {
    fun minutes(count: Long, past: Boolean): String

    fun hours(count: Long, past: Boolean): String

    fun days(count: Long, past: Boolean): String

    /** "Yesterday" or "Tomorrow". */
    fun nextDay(past: Boolean): String
}

/** From ICU, which each platform has under its own package. */
internal expect fun relativeTimeWords(locale: Locale, abbreviated: Boolean): RelativeTimeWords
