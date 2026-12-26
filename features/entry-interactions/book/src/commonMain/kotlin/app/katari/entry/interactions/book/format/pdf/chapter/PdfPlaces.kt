package app.katari.entry.interactions.book.format.pdf.chapter

import app.katari.core.pdf.outline.PdfTarget
import app.katari.entry.interactions.book.format.pdf.page.PdfPageContent
import app.katari.entry.interactions.book.format.pdf.page.PdfPageItem

/** The pages of a book with what is read on each, and what the places the file points at lead to. */
internal class PdfPlaces(val pages: List<PdfPageContent>) {
    val itemsByPage: List<List<PdfPageItem>> = pages.map(PdfPageContent::itemsInReadingOrder)
    private val positions = pages.withIndex().associate { (position, page) -> page.index to position }

    /** Null when nothing follows [target], such as on an empty last page. */
    fun itemAt(target: PdfTarget): PdfPageItem? {
        val position = positions[target.pageIndex] ?: return null
        val top = pages[position].space.topOf(target) ?: 0f
        return itemsByPage[position].firstOrNull { it.bottom >= top }
            ?: itemsByPage.asSequence().drop(position + 1).firstNotNullOfOrNull { it.firstOrNull() }
    }
}
