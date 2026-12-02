package app.katari.entry.interactions.book.document.reader.paging

import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem

/** Drops source blank lines at the physical page edges only. */
internal fun BookDocumentPageFragment.renderedTextBlock(): BookDocumentBlock {
    val block = item as BookDocumentViewerItem.Block
    val source = block.section.document.document.content.text
    var visibleStart = start
    var visibleEnd = end
    if (firstOnPage) {
        while (visibleStart < visibleEnd - 1 && source[block.content.logicalStart + visibleStart].isWhitespace()) {
            visibleStart++
        }
    }
    if (lastOnPage) {
        while (visibleEnd > visibleStart + 1 && source[block.content.logicalStart + visibleEnd - 1].isWhitespace()) {
            visibleEnd--
        }
    }
    return block.content.pageTextSlice(source, visibleStart, visibleEnd)
}
