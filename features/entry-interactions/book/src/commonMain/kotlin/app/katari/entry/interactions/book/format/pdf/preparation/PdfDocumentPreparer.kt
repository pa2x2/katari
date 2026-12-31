package app.katari.entry.interactions.book.format.pdf.preparation

import app.katari.core.pdf.PdfDocument
import app.katari.core.pdf.outline.PdfOutlineItem
import app.katari.entry.interactions.book.content.normalizedBookContentLanguages
import app.katari.entry.interactions.book.document.preparation.bookfile.PreparedBookFileDocument
import app.katari.entry.interactions.book.document.preparation.bookfile.convertDocuments
import app.katari.entry.interactions.book.format.html.prosechapter.css.CssViewport
import app.katari.entry.interactions.book.format.html.prosechapter.parsing.HtmlProseDocumentParser
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.HtmlProseSanitizationPolicy
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.HtmlProseSanitizer
import app.katari.entry.interactions.book.format.pdf.block.PdfBlock
import app.katari.entry.interactions.book.format.pdf.block.PdfBlockBuilder
import app.katari.entry.interactions.book.format.pdf.block.PdfHyphenation
import app.katari.entry.interactions.book.format.pdf.chapter.PdfChapterSplitter
import app.katari.entry.interactions.book.format.pdf.chapter.PdfContentsEntry
import app.katari.entry.interactions.book.format.pdf.chapter.PdfPlaces
import app.katari.entry.interactions.book.format.pdf.chapter.toContents
import app.katari.entry.interactions.book.format.pdf.page.PdfPageContent
import app.katari.entry.interactions.book.format.pdf.page.PdfTextMeasures
import app.katari.entry.interactions.book.format.pdf.page.readContent
import app.katari.entry.interactions.book.format.pdf.page.requireReadableText
import app.katari.entry.interactions.book.format.pdf.page.withDropCapitalsJoined
import app.katari.entry.interactions.book.format.pdf.page.withoutRunningLines
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withContext

/** Converts the pages of a PDF into the documents of its chapters. */
internal class PdfDocumentPreparer(
    private val document: PdfDocument,
    private val outline: List<PdfOutlineItem>,
) {
    suspend fun prepare(
        revision: String,
        viewport: CssViewport,
        onProgress: (Float) -> Unit,
    ): List<PreparedBookFileDocument> {
        val pages = readPages { onProgress(it * READING_SHARE) }
        return withContext(Dispatchers.Default) {
            val measures = PdfTextMeasures.of(pages.map(PdfPageContent::lines))
            val places = PdfPlaces(
                pages.map { it.copy(lines = it.lines.withDropCapitalsJoined(measures)) }.withoutRunningLines(measures),
            )
            places.pages.requireReadableText()
            val contents = outline.toContents { item -> item.target?.let(places::itemAt) }
            val chapters = PdfChapterSplitter(places.blocks(measures, contents)).split(contents)
            val anchors = PdfAnchors(places, contents, chapters)
            val hyphenation = PdfHyphenation(places.pages.flatMap(PdfPageContent::lines))
            val html = PdfChapterHtml(measures, hyphenation, anchors)
            chapters.convertDocuments({ onProgress(READING_SHARE + (1 - READING_SHARE) * it) }) { chapter ->
                val body = HtmlProseSanitizer.sanitize(
                    html.write(chapter.blocks).encodeToByteArray(),
                    HtmlProseSanitizationPolicy(
                        resolveLink = { href -> anchors.resolve(href, chapter.id) },
                        viewport = viewport,
                    ),
                )
                PreparedBookFileDocument(
                    document = HtmlProseDocumentParser().parse(chapter.id, revision, body, language),
                    title = chapter.title,
                )
            }
        }
    }

    private val language = listOfNotNull(document.language).normalizedBookContentLanguages().firstOrNull()

    /** Works out what one page says while the next is loaded, which only one thread at a time can do. */
    private suspend fun readPages(onProgress: (Float) -> Unit): List<PdfPageContent> = flow {
        repeat(document.pageCount) { index ->
            onProgress(index.toFloat() / document.pageCount)
            document.page(index)?.let { emit(index to it) }
        }
    }
        .flowOn(Dispatchers.IO)
        .map { (index, page) -> page.readContent(index) }
        .flowOn(Dispatchers.Default)
        .toList()

    private fun PdfPlaces.blocks(measures: PdfTextMeasures, contents: List<PdfContentsEntry>): List<PdfBlock> {
        val starts = contents.flatMap(PdfContentsEntry::withDescendants).mapNotNull(PdfContentsEntry::start).toSet()
        val builder = PdfBlockBuilder(measures, starts)
        pages.zip(itemsByPage).forEach { (page, items) -> builder.add(page, items) }
        return builder.build()
    }

    private companion object {
        /** How much of the work reading the pages is. */
        const val READING_SHARE = 0.6f
    }
}
