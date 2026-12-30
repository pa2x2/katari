package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentRichText
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.document.model.BookDocumentTableCell
import app.katari.entry.interactions.book.document.model.BookDocumentTableCellScope
import app.katari.entry.interactions.book.document.model.BookDocumentTableRow
import app.katari.entry.interactions.book.document.model.MAX_BOOK_DOCUMENT_TABLE_CELL_SPAN
import app.katari.entry.interactions.book.document.model.layoutBookDocumentTable
import org.jsoup.nodes.Element

/** Returns false for a table without cells, and for one wider than a table block can be, whose cells the caller stacks. */
internal fun HtmlProseBlockParser.addTableBlock(
    element: Element,
    style: BookDocumentStyle,
    inheritedFragments: List<String>,
    destination: MutableList<HtmlProseParsedBlock>,
): Boolean {
    val rowElements = element.select("tr").filter { it.nearestAncestor("table") === element }
    if (rowElements.isEmpty()) return false
    val captionElement = element.children().firstOrNull { it.normalName() == "caption" }
    val caption = captionElement?.let { parseInline(it.childNodes()) }?.takeIf { it.text.isNotBlank() }
    val parsedRows = rowElements.mapIndexedNotNull { rowIndex, row ->
        val cells = row.children().filter { it.normalName() in setOf("td", "th") }.map { cell ->
            val rowsLeft = minOf(rowElements.size - rowIndex, MAX_BOOK_DOCUMENT_TABLE_CELL_SPAN)
            claimSemanticUnit()
            ParsedTableCell(
                inline = parseInline(cell.childNodes()),
                header = cell.normalName() == "th",
                scope = cell.attr("scope").toTableScope(),
                columnSpan = cell.span("colspan"),
                rowSpan = cell.span("rowspan").coerceAtMost(rowsLeft),
                fragments = cell.fragments(),
            )
        }
        cells.takeIf(List<ParsedTableCell>::isNotEmpty)?.let { ParsedTableRow(it, row.fragments()) }
    }.withLastSpansInsideTable()
    if (parsedRows.isEmpty()) return false

    claimSemanticUnit()
    val canonical = StringBuilder()
    val anchors = linkedMapOf<String, Int>()
    val fragments = linkedSetOf<String>().apply {
        addAll(inheritedFragments)
        addAll(element.fragments())
    }
    val captionRich = caption?.let { value ->
        val start = canonical.length
        canonical.append(value.text)
        value.anchors.forEach { (fragment, offset) -> anchors.putIfAbsent(fragment, start + offset) }
        fragments += value.anchors.keys
        captionElement.fragments().forEach { fragment ->
            fragments += fragment
            anchors.putIfAbsent(fragment, start)
        }
        canonical.append('\n')
        value.toRichText(start)
    }
    val rows = parsedRows.map { row ->
        fragments += row.fragments
        row.fragments.forEach { fragment -> anchors.putIfAbsent(fragment, canonical.length) }
        val cells = row.cells.mapIndexed { index, cell ->
            val start = canonical.length
            canonical.append(cell.inline.text)
            cell.inline.anchors.forEach { (fragment, offset) -> anchors.putIfAbsent(fragment, start + offset) }
            fragments += cell.inline.anchors.keys
            fragments += cell.fragments
            cell.fragments.forEach { fragment -> anchors.putIfAbsent(fragment, start) }
            val model = BookDocumentTableCell(
                content = cell.inline.toRichText(start),
                header = cell.header,
                scope = cell.scope,
                columnSpan = cell.columnSpan,
                rowSpan = cell.rowSpan,
            )
            canonical.append(if (index == row.cells.lastIndex) '\n' else '\t')
            model
        }
        BookDocumentTableRow(cells)
    }
    val layout = rows.layoutBookDocumentTable() ?: return false
    canonical.append('\n')
    claimCanonicalText(canonical.length)
    destination += HtmlProseParsedBlock(
        text = canonical.toString(),
        plainText = buildList {
            caption?.text?.let(::add)
            parsedRows.forEach { row -> add(row.cells.joinToString("\t") { it.inline.text }) }
        }.joinToString("\n").trim(),
        role = BookDocumentBlockRole(BookDocumentBlockKind.TABLE),
        content = BookDocumentBlockContent.Table(captionRich, rows, layout.columnCount),
        style = style,
        explicitId = element.fragments().firstOrNull() ?: inheritedFragments.firstOrNull(),
        fragments = fragments.toList(),
        anchors = anchors,
    )
    return true
}

private data class ParsedTableRow(
    val cells: List<ParsedTableCell>,
    val fragments: List<String>,
)

private data class ParsedTableCell(
    val inline: HtmlProseInlineFragment,
    val header: Boolean,
    val scope: BookDocumentTableCellScope?,
    val columnSpan: Int,
    val rowSpan: Int,
    val fragments: List<String>,
)

private fun Element.span(attribute: String): Int =
    (attr(attribute).trim().toIntOrNull() ?: 1).coerceIn(1, MAX_BOOK_DOCUMENT_TABLE_CELL_SPAN)

/** Pages write a span larger than the table for "all columns", which would leave columns with nothing in them. */
private fun List<ParsedTableRow>.withLastSpansInsideTable(): List<ParsedTableRow> {
    val columns = maxOfOrNull { row -> row.cells.dropLast(1).sumOf { it.columnSpan } + 1 } ?: return this
    return map { row ->
        val last = row.cells.last()
        val room = columns - row.cells.dropLast(1).sumOf { it.columnSpan }
        if (last.columnSpan <= room) row else row.copy(cells = row.cells.dropLast(1) + last.copy(columnSpan = room))
    }
}

private fun Element.nearestAncestor(tag: String): Element? {
    var current = parent()
    while (current != null) {
        if (current.normalName() == tag) return current
        current = current.parent()
    }
    return null
}

private fun String.toTableScope(): BookDocumentTableCellScope? = when (trim().lowercase()) {
    "row" -> BookDocumentTableCellScope.ROW
    "col" -> BookDocumentTableCellScope.COLUMN
    "rowgroup" -> BookDocumentTableCellScope.ROW_GROUP
    "colgroup" -> BookDocumentTableCellScope.COLUMN_GROUP
    else -> null
}
