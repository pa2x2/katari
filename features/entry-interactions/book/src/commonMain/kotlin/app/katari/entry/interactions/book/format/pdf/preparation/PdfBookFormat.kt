package app.katari.entry.interactions.book.format.pdf.preparation

import app.katari.core.pdf.PdfDocument
import app.katari.core.pdf.PdfOpenException
import app.katari.core.pdf.outline.PdfOutlineItem
import app.katari.entry.interactions.book.document.preparation.bookfile.BookFileFormat
import app.katari.entry.interactions.book.document.preparation.bookfile.BookFileResources
import app.katari.entry.interactions.book.document.preparation.bookfile.OpenedBookFile
import app.katari.entry.interactions.book.document.preparation.bookfile.PreparedBookFileDocument
import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseChapterContract
import app.katari.entry.interactions.book.format.html.prosechapter.css.CssViewport
import app.katari.entry.interactions.book.format.pdf.PdfContract
import app.katari.entry.interactions.book.format.pdf.chapter.PdfContentsEntry
import app.katari.entry.interactions.book.format.pdf.chapter.toContents
import app.katari.entry.interactions.book.format.pdf.resource.PdfPictureLoader
import app.katari.entry.interactions.book.preparation.BookRefusedException
import app.katari.entry.interactions.book.publication.BookLocator
import app.katari.entry.interactions.book.publication.BookNavigationItem
import app.katari.entry.interactions.book.publication.BookReadingDirection
import app.katari.entry.interactions.book.publication.BookResource
import app.katari.entry.interactions.book.publication.BookWritingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.i18n.*
import java.io.File

internal class PdfBookFormat : BookFileFormat {
    override val id = "pdf"
    override val name = "PDF"
    override val mediaType = PdfContract.FORMAT

    override suspend fun open(file: File): OpenedBookFile = withContext(Dispatchers.IO) {
        val document = try {
            PdfDocument.open(file)
        } catch (_: PdfOpenException.Protected) {
            throw BookRefusedException(MR.strings.book_pdf_refused_protected)
        }
        try {
            OpenedPdf(document, document.outline())
        } catch (error: Throwable) {
            document.close()
            throw error
        }
    }
}

private class OpenedPdf(
    private val document: PdfDocument,
    private val outline: List<PdfOutlineItem>,
) : OpenedBookFile {
    override val languages = listOfNotNull(document.language)
    override val readingDirection: BookReadingDirection? = null
    override val writingMode: BookWritingMode? = null

    override suspend fun prepareDocuments(
        revision: String,
        resources: BookFileResources,
        viewport: CssViewport,
        onProgress: (Float) -> Unit,
    ) = PdfDocumentPreparer(document, outline).prepare(revision, viewport, onProgress)

    override fun readingOrder(documents: List<PreparedBookFileDocument>) = documents.map {
        BookResource(it.document.resourceId, HtmlProseChapterContract.FORMAT, title = null)
    }

    override suspend fun navigation(documents: List<PreparedBookFileDocument>): List<BookNavigationItem> {
        val resourceIds = documents.flatMap { document ->
            document.document.anchors.keys.map { it to document.document.resourceId }
        }.toMap()
        return outline.toContents { null }.navigation(resourceIds).ifEmpty {
            documents.filter { it.title != null }
                .map { BookNavigationItem(it.title, BookLocator(it.document.resourceId, progression = 0.0)) }
        }
    }

    private fun List<PdfContentsEntry>.navigation(resourceIds: Map<String, String>): List<BookNavigationItem> =
        mapNotNull { entry ->
            val children = entry.children.navigation(resourceIds)
            val target = resourceIds[entry.anchor]?.let {
                BookLocator(it, progression = 0.0, fragments = listOf(entry.anchor))
            } ?: children.firstOrNull()?.target ?: return@mapNotNull null
            BookNavigationItem(entry.title, target, children)
        }

    override fun resourceLoader(resources: BookFileResources) = PdfPictureLoader(document)

    override fun close() = document.close()
}
