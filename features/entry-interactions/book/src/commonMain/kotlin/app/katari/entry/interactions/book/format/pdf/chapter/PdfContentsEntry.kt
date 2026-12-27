package app.katari.entry.interactions.book.format.pdf.chapter

import app.katari.core.pdf.outline.PdfOutlineItem
import app.katari.entry.interactions.book.format.pdf.page.PdfPageItem

/** An entry of the file's contents list, with where in the book it leads. */
internal class PdfContentsEntry(
    val title: String?,
    val start: PdfPageItem?,
    val anchor: String,
    val children: List<PdfContentsEntry>,
) {
    fun withDescendants(): List<PdfContentsEntry> = listOf(this) + children.flatMap(PdfContentsEntry::withDescendants)
}

/**
 * The entries' [PdfContentsEntry.anchor]s follow from the contents list alone, so the list of a book prepared earlier
 * finds its places in the prepared documents. [startOf] gives where an item leads.
 */
internal fun List<PdfOutlineItem>.toContents(startOf: (PdfOutlineItem) -> PdfPageItem?): List<PdfContentsEntry> {
    var count = 0
    fun List<PdfOutlineItem>.entries(): List<PdfContentsEntry> = map { item ->
        PdfContentsEntry(
            title = item.title.replace(WHITESPACE, " ").trim().takeIf(String::isNotEmpty),
            anchor = "contents-${count++}",
            start = startOf(item),
            children = item.children.entries(),
        )
    }
    return entries()
}

private val WHITESPACE = Regex("""\s+""")
