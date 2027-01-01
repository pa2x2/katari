package app.katari.entry.interactions.book.document.reader.paging

import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentTableCaptionSide
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerItem
import tachiyomi.domain.entry.model.EntryChapter

/**
 * Packs measured fragments into pages, preserving source line boundaries and explicit transitions. A block
 * [takesOwnPage] holds for gets a scrollable page to itself, shared only with a table's caption, and is not measured.
 */
internal fun assembleBookDocumentPages(
    items: List<BookDocumentViewerItem<EntryChapter>>,
    pageHeight: Int,
    takesOwnPage: (BookDocumentViewerItem.Block<EntryChapter>) -> Boolean,
    measure: (BookDocumentPageFragment) -> Pair<Int, List<Int>>,
): List<BookDocumentPage> {
    val pages = mutableListOf<BookDocumentPage>()
    val fragments = mutableListOf<BookDocumentPageFragment>()
    var used = 0
    var sectionKey: String? = null
    var captionFollows = false
    fun flush() {
        if (fragments.isNotEmpty()) {
            fragments[fragments.lastIndex] = fragments.last().copy(lastOnPage = true)
            pages += BookDocumentPage(fragments.toList())
        }
        fragments.clear()
        used = 0
    }
    items.forEach { item ->
        // Publication sections begin on a new page, independently of the retained chapter window.
        val group = item.paginationGroup()
        if (sectionKey != group) flush()
        sectionKey = group
        if (item is BookDocumentViewerItem.Transition) {
            flush()
            val fragment = BookDocumentPageFragment(item, firstOnPage = true, lastOnPage = true)
            pages += BookDocumentPage(listOf(fragment), scrollable = true)
        } else if (item is BookDocumentViewerItem.Block) {
            if (captionFollows) {
                captionFollows = false
                val table = pages.removeAt(pages.lastIndex).fragments
                pages += BookDocumentPage(
                    table.map { it.copy(lastOnPage = false) } + BookDocumentPageFragment(item, lastOnPage = true),
                    scrollable = true,
                )
                return@forEach
            }
            if (takesOwnPage(item)) {
                val captionSide = (item.content.content as? BookDocumentBlockContent.Table)?.caption
                val caption = fragments.lastOrNull()
                    ?.takeIf { captionSide == BookDocumentTableCaptionSide.ABOVE && it.start == 0 }
                if (caption != null) fragments.removeAt(fragments.lastIndex)
                flush()
                pages += BookDocumentPage(
                    listOfNotNull(
                        caption?.copy(firstOnPage = true),
                        BookDocumentPageFragment(item, firstOnPage = caption == null, lastOnPage = true),
                    ),
                    scrollable = true,
                )
                captionFollows = captionSide == BookDocumentTableCaptionSide.BELOW
                return@forEach
            }
            var start = 0
            val end = item.content.logicalLength
            while (start < end) {
                val whole =
                    BookDocumentPageFragment(item, start, end, firstOnPage = fragments.isEmpty(), lastOnPage = true)
                val (height, lineEnds) = measure(whole)
                if (height <= pageHeight - used) {
                    fragments += whole.copy(lastOnPage = false)
                    used += measure(whole.copy(lastOnPage = false)).first
                    start = end
                    continue
                }
                val candidates = if (item.content.content is BookDocumentBlockContent.Text) {
                    lineEnds.map { start + it }.filter { it > start && it < end }
                } else {
                    emptyList()
                }
                fun cutAfterLine(lineEnd: Int): BookDocumentPageFragment {
                    // Keep source whitespace with the preceding line so a continuation cannot
                    // start with empty paragraph lines or become a whitespace-only page.
                    var cutEnd = lineEnd
                    val text = item.section.document.document.content.text
                    while (cutEnd < end && text[item.content.logicalStart + cutEnd].isWhitespace()) {
                        cutEnd++
                    }
                    return whole.copy(end = cutEnd)
                }
                fun fits(fragment: BookDocumentPageFragment) = measure(fragment).first <= pageHeight - used
                var low = 0
                var high = candidates.lastIndex
                var fitting: BookDocumentPageFragment? = null
                while (low <= high) {
                    val middle = (low + high) / 2
                    val candidate = cutAfterLine(candidates[middle])
                    if (fits(candidate)) {
                        fitting = candidate
                        low = middle + 1
                    } else {
                        high = middle - 1
                    }
                }
                // A cut wraps on its own, and with hyphenation the paragraph's first lines can then take one line more
                // than they do in the whole paragraph. A cut too tall only for that fits without its last line, which
                // can change how the rest wraps once more.
                val reached = fitting?.end ?: start
                candidates.getOrNull(low)?.let { lineEnd ->
                    generateSequence(cutAfterLine(lineEnd)) { cut ->
                        measure(cut).second.getOrNull(low)?.let {
                            cutAfterLine(start + it)
                        }?.takeIf { it.end < cut.end }
                    }.takeWhile { it.end > reached }.firstOrNull(::fits)?.let { fitting = it }
                }
                if (fitting != null) {
                    fragments += fitting
                    start = fitting.end
                    flush()
                } else if (fragments.isNotEmpty()) {
                    flush()
                } else {
                    // A single line or rich block can exceed even an empty page at large text sizes.
                    pages += BookDocumentPage(listOf(whole), scrollable = true)
                    start = end
                }
            }
        }
    }
    flush()
    return pages
}

/**
 * Whether this block takes a scrollable page of its own. Expansion, resource loading and table adaptation can change
 * its height after measurement, so a page of its own keeps the whole block and its actions in reach. A picture whose
 * size is read already ([isPictureSizeKnown], by its resource id) keeps its height and shares the page with the text
 * around it.
 */
internal fun BookDocumentViewerItem.Block<*>.takesPageOfItsOwn(isPictureSizeKnown: (String) -> Boolean): Boolean =
    content.content.changesHeightAfterMeasurement(isPictureSizeKnown)

private fun BookDocumentBlockContent.changesHeightAfterMeasurement(
    isPictureSizeKnown: (String) -> Boolean,
): Boolean = when (this) {
    is BookDocumentBlockContent.Figure -> !isPictureSizeKnown(image.resourceId)
    is BookDocumentBlockContent.Disclosure,
    is BookDocumentBlockContent.Table,
    -> true
    // A row of text items measures once; one holding a table or an unread image grows when those adapt or load.
    is BookDocumentBlockContent.SideBySide -> items.any { item ->
        item.body.blocks.any { it.content.changesHeightAfterMeasurement(isPictureSizeKnown) }
    }
    else -> false
}
