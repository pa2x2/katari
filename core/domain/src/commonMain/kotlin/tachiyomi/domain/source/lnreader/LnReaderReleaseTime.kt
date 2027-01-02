package tachiyomi.domain.source.lnreader

import app.katari.core.common.time.isoTimeMillis
import app.katari.core.common.time.parseWhole
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.TemporalAccessor
import java.time.temporal.TemporalQueries
import java.util.Locale

/**
 * A chapter's `releaseTime` as a time in epoch milliseconds, or else the site's text to show as it is.
 *
 * Plugins send ISO 8601 times, epoch numbers, the site's own wording, or what dayjs formats: the runtime's dayjs is
 * LNReader's in English, so `format('LLL')` gives "October 26, 2026 11:20 PM". A format dayjs left unexpanded ("LLL"),
 * "Invalid Date" and blanks say nothing.
 */
class LnReaderReleaseTime(val date: Long, val text: String?)

fun lnReaderReleaseTime(value: JsonElement?, zone: ZoneId = ZoneId.systemDefault()): LnReaderReleaseTime? {
    val primitive = value as? JsonPrimitive ?: return null
    if (!primitive.isString) return primitive.doubleOrNull?.let { epoch(it.toLong()) }
    val text = primitive.content.trim().takeIf { it.isNotEmpty() && it !in NOTHING } ?: return null
    if (text.all(Char::isDigit)) text.toLongOrNull()?.let { return epoch(it) }
    return parse(text, zone)?.let { LnReaderReleaseTime(it, null) } ?: LnReaderReleaseTime(0L, text)
}

// Seconds until the year 5138, milliseconds after 1973
private fun epoch(value: Long) = LnReaderReleaseTime(if (value < 100_000_000_000L) value * 1000 else value, null)

private fun parse(text: String, zone: ZoneId): Long? {
    isoTimeMillis(text, zone)?.let { return it }
    for (format in ENGLISH_DATES) {
        format.parseWhole(text)?.let { return it.toEpochMilli(zone) }
    }
    return null
}

private fun TemporalAccessor.toEpochMilli(zone: ZoneId): Long {
    val date = LocalDate.from(this)
    val time = query(TemporalQueries.localTime()) ?: LocalTime.MIDNIGHT
    return LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()
}

private val NOTHING = setOf("L", "LL", "LLL", "LLLL", "l", "ll", "lll", "llll", "LT", "LTS", "Invalid Date")

// dayjs's English LLLL, LLL, LL, the short month forms sites use alike, and JavaScript's Date.toDateString()
private val ENGLISH_DATES: List<DateTimeFormatter> = listOf(
    "EEEE, MMMM d, yyyy h:mm a",
    "MMMM d, yyyy h:mm a",
    "MMMM d, yyyy",
    "MMM d, yyyy h:mm a",
    "MMM d, yyyy",
    "d MMMM yyyy",
    "d MMM yyyy",
    "EEE MMM d yyyy",
).map { pattern ->
    DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern).toFormatter(Locale.ENGLISH)
}
