package app.katari.core.common.time

import java.text.ParsePosition
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatter.ISO_INSTANT
import java.time.format.DateTimeFormatter.ISO_LOCAL_DATE
import java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME
import java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.TemporalAccessor
import java.util.Locale

/**
 * The ISO 8601 date or time [text] is, in epoch milliseconds, or null when it is neither. One that names no offset is
 * in [zone], and a date alone is the start of its day there.
 */
fun isoTimeMillis(text: String, zone: ZoneId): Long? {
    ISO_OFFSET_DATE_TIME.parseWhole(text)?.let { return OffsetDateTime.from(it).toInstant().toEpochMilli() }
    ISO_INSTANT.parseWhole(text)?.let { return Instant.from(it).toEpochMilli() }
    ISO_COMPACT_OFFSET.parseWhole(text)?.let { return OffsetDateTime.from(it).toInstant().toEpochMilli() }
    ISO_LOCAL_DATE_TIME.parseWhole(text.replaceFirst(' ', 'T'))?.let {
        return LocalDateTime.from(it).atZone(zone).toInstant().toEpochMilli()
    }
    ISO_LOCAL_DATE.parseWhole(text)?.let { return LocalDate.from(it).atStartOfDay(zone).toInstant().toEpochMilli() }
    return null
}

/** What all of [text] says in this format, or null when it doesn't fit. */
fun DateTimeFormatter.parseWhole(text: String): TemporalAccessor? {
    // parse() throws for every format a text doesn't fit, and a long chapter list tries several per chapter (D112)
    val position = ParsePosition(0)
    parseUnresolved(text, position) ?: return null
    if (position.errorIndex >= 0 || position.index != text.length) return null
    // Resolving still throws where the text's fields disagree, such as a weekday that isn't the date's
    return runCatching { parse(text) }.getOrNull()
}

// Java's and many APIs' ISO form, whose offset has no colon: 2025-01-29T15:10:03.000+0000
private val ISO_COMPACT_OFFSET: DateTimeFormatter = DateTimeFormatterBuilder()
    .append(ISO_LOCAL_DATE_TIME)
    .appendOffset("+HHMM", "Z")
    .toFormatter(Locale.ROOT)
