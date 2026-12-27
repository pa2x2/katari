package app.katari.localtitle.inside.epub

import app.katari.core.archive.EpubReader
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.details.LocalTitleDetails
import eu.kanade.tachiyomi.util.lang.htmlDecode
import java.text.ParseException
import java.text.SimpleDateFormat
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
        date = date?.text()?.let(::parseDate),
    )
}

private fun parseDate(text: String): Long? = try {
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.getDefault()).parse(text)?.time
} catch (_: ParseException) {
    null
}
