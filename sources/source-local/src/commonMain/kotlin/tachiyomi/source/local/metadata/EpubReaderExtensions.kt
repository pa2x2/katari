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

/**
 * Fills entry and chapter metadata using this epub file's metadata.
 */
internal fun EpubReader.fillMetadata(entry: LocalEntryMetadata, chapter: LocalEntryChapterMetadata) {
    val ref = getPackageHref()
    val doc = getPackageDocument(ref)

    val title = doc.getElementsByTag("dc:title").first()
    val publisher = doc.getElementsByTag("dc:publisher").first()
    val creator = doc.getElementsByTag("dc:creator").first()
    val description = doc.getElementsByTag("dc:description").first()
    var date = doc.getElementsByTag("dc:date").first()
    if (date == null) {
        date = doc.select("meta[property=dcterms:modified]").first()
    }

    creator?.text()?.let { entry.author = it }
    description?.text()?.let { entry.description = it }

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
