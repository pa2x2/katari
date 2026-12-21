package tachiyomi.source.local.metadata

import app.katari.core.archive.EpubReader
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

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
