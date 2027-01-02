package app.katari.localtitle.inside.epub

import app.katari.core.archive.EpubReader
import app.katari.core.common.time.isoTimeMillis
import app.katari.core.common.time.parseWhole
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.details.LocalTitleDetails
import eu.kanade.tachiyomi.util.lang.htmlDecode
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale

internal fun EpubReader.getTitle(): String? =
    getPackageDocument(getPackageHref()).getElementsByTag("dc:title").first()?.text()?.ifBlank { null }

/** Who wrote the book, what it is about and its language, where the epub says. */
internal fun EpubReader.titleInside(): LocalTitleDetails {
    val document = getPackageDocument(getPackageHref())
    return LocalTitleDetails(
        author = document.getElementsByTag("dc:creator")
            .map { it.text() }
            .filter(String::isNotBlank)
            .joinToString()
            .ifEmpty { null },
        // Often written as HTML
        description = document.getElementsByTag("dc:description").first()?.text()?.htmlDecode()?.trim()
            ?.ifBlank { null },
        language = document.getElementsByTag("dc:language").first()?.text()?.ifBlank { null },
    )
}

/** What the epub says about the chapter of a comic it is. */
internal fun EpubReader.chapterInside(): ChapterInside {
    val document = getPackageDocument(getPackageHref())
    val credit = document.getElementsByTag("dc:publisher").first() ?: document.getElementsByTag("dc:creator").first()
    val date = document.getElementsByTag("dc:date").first()
        ?: document.select("meta[property=dcterms:modified]").first()
    return ChapterInside(
        name = document.getElementsByTag("dc:title").first()?.text(),
        scanlators = credit?.let { listOf(it.text()) },
        date = date?.text()?.let(::epubDateMillis),
    )
}

/**
 * The date [text] names, in epoch milliseconds. An epub may leave out the time of day, the day and the month, which then
 * mean the first. Null for what is no date, and for one before 1970: Calibre writes the year 101 when it knows none.
 */
internal fun epubDateMillis(text: String, zone: ZoneId = ZoneId.systemDefault()): Long? {
    val millis = isoTimeMillis(text, zone)
        ?: YEAR_OR_MONTH.parseWhole(text)?.let { LocalDate.from(it).atStartOfDay(zone).toInstant().toEpochMilli() }
    return millis?.takeIf { it > 0 }
}

private val YEAR_OR_MONTH: DateTimeFormatter = DateTimeFormatterBuilder()
    .appendPattern("uuuu[-MM]")
    .parseDefaulting(ChronoField.MONTH_OF_YEAR, 1)
    .parseDefaulting(ChronoField.DAY_OF_MONTH, 1)
    .toFormatter(Locale.ROOT)
