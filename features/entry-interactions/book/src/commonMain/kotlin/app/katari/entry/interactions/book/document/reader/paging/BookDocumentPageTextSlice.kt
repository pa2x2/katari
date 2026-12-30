package app.katari.entry.interactions.book.document.reader.paging

import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentRichText
import app.katari.entry.interactions.book.document.model.BookDocumentTextRange

/** Retains source ranges and inline semantics when a paragraph continues on another page. */
internal fun BookDocumentBlock.pageTextSlice(sourceText: String, start: Int, end: Int): BookDocumentBlock {
    val textContent = content as BookDocumentBlockContent.Text
    require(start in 0 until end && end <= logicalLength)
    if (start == 0 && end == logicalLength) return this
    val text = sourceText.substring(logicalStart + start, logicalStart + end)
    val value = BookDocumentRichText(
        text = text,
        range = BookDocumentTextRange(0, text.length),
        links = links.mapNotNull { link ->
            val from = maxOf(start, link.start)
            val to = minOf(end, link.endExclusive)
            if (from < to) link.copy(start = from - start, endExclusive = to - start) else null
        },
        inlineStyles = inlineStyles.mapNotNull { span ->
            span.clipped(start, end)?.let { it.copy(start = it.start - start, endExclusive = it.endExclusive - start) }
        },
    )
    return copy(
        content = textContent.copy(value = value),
        plainText = text.trim(),
        style = if (start > 0) style.copy(flow = style.flow.copy(listMarker = null)) else style,
        logicalStart = logicalStart + start,
        logicalEndExclusive = logicalStart + end,
    )
}
