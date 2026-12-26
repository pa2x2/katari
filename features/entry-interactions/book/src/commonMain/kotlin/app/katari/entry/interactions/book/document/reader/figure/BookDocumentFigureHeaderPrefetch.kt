package app.katari.entry.interactions.book.document.reader.figure

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import app.katari.entry.interactions.book.document.preparation.resourceRequirements
import app.katari.entry.interactions.book.document.reader.BookDocumentSection
import app.katari.entry.interactions.book.document.reader.LocalBookDocumentResourceDecoding
import app.katari.entry.interactions.book.document.resource.BookDocumentImageHeaders
import app.katari.entry.interactions.book.preparation.BookPublicationResourceLoader
import app.katari.entry.interactions.book.preparation.BookResourceContentKind

/**
 * Reads the image headers of every loaded section in the background, so a figure scrolled into view from above
 * for the first time, such as after reopening the book below it, already has its height. Returns the
 * loaders of the sections read through, by section key. A section is added once with all its headers, so pages are
 * filled anew once for a section and not for every picture in it.
 */
@Composable
internal fun prefetchBookDocumentFigureHeaders(
    sections: List<BookDocumentSection<*>>,
): Map<String, BookPublicationResourceLoader> {
    val decoding = LocalBookDocumentResourceDecoding.current
    val readSections = remember { mutableStateMapOf<String, BookPublicationResourceLoader>() }
    LaunchedEffect(sections, decoding) {
        readSections.keys.retainAll(sections.map { it.key }.toSet())
        sections.forEach { section ->
            val loader = section.resourceLoader ?: return@forEach
            section.document.document.resourceRequirements()
                .filterValues { it.contentKind == BookResourceContentKind.DOCUMENT_IMAGE }
                .keys
                .forEach { resourceId -> val _ = BookDocumentImageHeaders.read(loader, resourceId, decoding) }
            readSections[section.key] = loader
        }
    }
    return readSections
}
