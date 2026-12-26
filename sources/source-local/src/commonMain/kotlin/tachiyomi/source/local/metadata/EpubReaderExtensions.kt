package tachiyomi.source.local.metadata

import app.katari.core.archive.EpubReader
import eu.kanade.tachiyomi.util.lang.htmlDecode
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

internal fun EpubReader.getTitle(): String? =
    getPackageDocument(getPackageHref()).getElementsByTag("dc:title").first()?.text()?.ifBlank { null }

/** Fills in who wrote the book, what it is about and its language, where the epub says. */
internal fun EpubReader.fillBookMetadata(entry: LocalEntryMetadata) {
    val document = getPackageDocument(getPackageHref())
    val authors = document.getElementsByTag("dc:creator").map { it.text() }.filter(String::isNotBlank)
    if (authors.isNotEmpty()) entry.author = authors.joinToString()
    // Often written as HTML
    document.getElementsByTag("dc:description").first()?.text()?.htmlDecode()?.trim()?.ifBlank { null }
        ?.let { entry.description = it }
    document.getElementsByTag("dc:language").first()?.text()?.ifBlank { null }?.let { entry.language = it }
}

/** Fills in the chapter of a comic this epub is. */
internal fun EpubReader.fillChapterMetadata(chapter: LocalEntryChapterMetadata) {
    val doc = getPackageDocument(getPackageHref())

    val title = doc.getElementsByTag("dc:title").first()
    val publisher = doc.getElementsByTag("dc:publisher").first()
    val creator = doc.getElementsByTag("dc:creator").first()
    var date = doc.getElementsByTag("dc:date").first()
    if (date == null) {
        date = doc.select("meta[property=dcterms:modified]").first()
    }

    title?.text()?.let { chapter.name = it }

    if (publisher != null) {
        chapter.scanlators = listOf(publisher.text())
    } else if (creator != null) {
        chapter.scanlators = listOf(creator.text())
    }

    if (date != null) {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.getDefault())
        try {
            val parsedDate = dateFormat.parse(date.text())
            if (parsedDate != null) {
                chapter.dateUpload = parsedDate.time
            }
        } catch (e: ParseException) {
            // Empty
        }
    }
}
