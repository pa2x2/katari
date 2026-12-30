package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentBoxStyle
import app.katari.entry.interactions.book.document.model.BookDocumentGridTrack
import app.katari.entry.interactions.book.document.model.BookDocumentItemAlignment
import app.katari.entry.interactions.book.document.model.BookDocumentItemSizing
import app.katari.entry.interactions.book.document.model.BookDocumentSideBySideLayout
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.document.model.BookDocumentTableCaptionSide
import app.katari.entry.interactions.book.document.model.BookDocumentTableCell
import app.katari.entry.interactions.book.document.model.BookDocumentTableCellScope
import app.katari.entry.interactions.book.document.model.BookDocumentTableRow
import app.katari.entry.interactions.book.document.model.MAX_BOOK_DOCUMENT_TABLE_CELL_SPAN
import app.katari.entry.interactions.book.document.model.layoutBookDocumentTable
import app.katari.entry.interactions.book.format.html.prosechapter.css.CssLength
import app.katari.entry.interactions.book.format.html.prosechapter.css.parseCssLength
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.TABLE_CAPTION_ABOVE
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.TABLE_CAPTION_ATTRIBUTE
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.TABLE_CAPTION_BELOW
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentBoxStyle
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentStyle
import app.katari.entry.interactions.book.format.html.prosechapter.style.resolvedFor
import app.katari.entry.interactions.book.format.html.prosechapter.style.withoutSpacing
import org.jsoup.nodes.Element

/** Whether every cell of [this] table is a text, so the table can be drawn as rows and columns that scroll as one. */
internal fun Element.isDataTable(): Boolean = tableColumns() > 1 && ownRows().all { row ->
    row.ownCells().all { cell -> cell.select(CONTENT_BEYOND_TEXT).all { it.emojiText() != null } }
}

/** The most cells a row of [this] table has. */
internal fun Element.tableColumns(): Int = ownRows().maxOfOrNull { it.ownCells().size } ?: 0

private fun Element.ownRows(): List<Element> = select("tr").filter { it.nearestAncestor("table") === this }

private fun Element.ownCells(): List<Element> = children().filter { it.normalName() in setOf("td", "th") }

/** Returns false for a table wider than a table block can be, whose cells the caller stacks. */
internal fun HtmlProseBlockParser.addTableBlock(
    element: Element,
    box: BookDocumentBoxStyle?,
    style: BookDocumentStyle,
    inheritedFragments: List<String>,
    destination: MutableList<HtmlProseParsedBlock>,
): Boolean {
    val rowElements = element.ownRows()
    val parsedRows = rowElements.mapIndexedNotNull { rowIndex, row ->
        val rowStyle = style.resolvedInside(element, row)
        val cells = row.ownCells().map { cell ->
            val rowsLeft = minOf(rowElements.size - rowIndex, MAX_BOOK_DOCUMENT_TABLE_CELL_SPAN)
            // A paragraph that is all of a cell says how its text looks
            val textElement = cell.children().singleOrNull()
                ?.takeIf { it.normalName() == "p" && cell.ownText().isBlank() } ?: cell
            val ownStyle = rowStyle.resolvedFor(cell)
            val cellStyle = if (textElement === cell) ownStyle else ownStyle.resolvedFor(textElement)
            claimSemanticUnit()
            ParsedTableCell(
                inline = parseInline(textElement.childNodes(), textElement, cellStyle),
                header = cell.normalName() == "th",
                scope = cell.attr("scope").toTableScope(),
                columnSpan = cell.span("colspan"),
                rowSpan = cell.span("rowspan").coerceAtMost(rowsLeft),
                style = cellStyle.withoutSpacing(),
                verticalAlignment = cell.verticalAlignment(),
                box = cell.documentBoxStyle(cellStyle, container = false) ?: BookDocumentBoxStyle(),
                fragments = (cell.fragments() + textElement.fragments()).distinct(),
            )
        }
        cells.takeIf(List<ParsedTableCell>::isNotEmpty)?.let { ParsedTableRow(it, row.fragments()) }
    }.withLastSpansInsideTable()

    claimSemanticUnit()
    val canonical = StringBuilder()
    val anchors = linkedMapOf<String, Int>()
    val fragments = linkedSetOf<String>().apply {
        addAll(inheritedFragments)
        addAll(element.fragments())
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
                style = cell.style,
                verticalAlignment = cell.verticalAlignment,
                box = cell.box,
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
        plainText = parsedRows.joinToString("\n") { row -> row.cells.joinToString("\t") { it.inline.text } }.trim(),
        role = BookDocumentBlockRole(BookDocumentBlockKind.TABLE),
        content = BookDocumentBlockContent.Table(
            rows = rows,
            columnCount = layout.columnCount,
            drawnByBook = box?.decorated == true || rows.any { row -> row.cells.any { it.box.decorated } },
            // A border or background goes around the row, so the columns have to reach it
            fillsWidth =
            box?.decorated == true || element.documentStyle("width").let { it.isNotEmpty() && it != "auto" },
            caption = when (element.attr(TABLE_CAPTION_ATTRIBUTE)) {
                TABLE_CAPTION_ABOVE -> BookDocumentTableCaptionSide.ABOVE
                TABLE_CAPTION_BELOW -> BookDocumentTableCaptionSide.BELOW
                else -> null
            },
        ),
        style = style,
        explicitId = element.fragments().firstOrNull() ?: inheritedFragments.firstOrNull(),
        fragments = fragments.toList(),
        anchors = anchors,
    )
    return true
}

/** Adds a table whose cells hold more than text, such as pictures or lists, as a grid of its cells. */
internal fun HtmlProseBlockParser.addTableGrid(
    element: Element,
    style: BookDocumentStyle,
    noteContext: Boolean,
    inheritedFragments: List<String>,
    destination: HtmlProseBlockFlow,
): Boolean {
    val rows = element.ownRows()
    val tracks = arrayOfNulls<BookDocumentGridTrack>(element.tableColumns())
    val items = rows.flatMap { row ->
        val rowStyle = style.resolvedInside(element, row)
        var column = 0
        row.ownCells().mapNotNull { cell ->
            val span = cell.span("colspan").coerceAtMost(tracks.size - column).coerceAtLeast(1)
            val cellColumn = column.coerceAtMost(tracks.lastIndex)
            column += span
            if (span == 1) tracks[cellColumn] = tracks[cellColumn] ?: cell.columnTrack()
            val blocks = HtmlProseBlockFlow()
            addItemElement(cell, rowStyle, noteContext, blocks)
            if (blocks.isEmpty()) null else blocks to BookDocumentItemSizing(column = cellColumn, columnSpan = span)
        }
    }
    val layout = BookDocumentSideBySideLayout.Grid(columns = tracks.map { it ?: BookDocumentGridTrack.Auto })
    return addItems(element, layout, items, style, inheritedFragments, destination)
}

private fun Element.columnTrack(): BookDocumentGridTrack? = when (val width = parseCssLength(documentStyle("width"))) {
    null -> null
    is CssLength.Percent -> BookDocumentGridTrack.OfRow((width.value / 100f).coerceIn(0f, 1f))
    else -> width.toEm()?.let { BookDocumentGridTrack.Fixed(it.coerceIn(0f, MAX_COLUMN_EM)) }
}

/** The style of [row] and the row group around it, inside [table] styled `this`. */
private fun BookDocumentStyle.resolvedInside(table: Element, row: Element): BookDocumentStyle {
    val group = row.parent()?.takeIf { it !== table }
    return (if (group == null) this else resolvedFor(group)).resolvedFor(row)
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
    val style: BookDocumentStyle,
    val verticalAlignment: BookDocumentItemAlignment,
    val box: BookDocumentBoxStyle,
    val fragments: List<String>,
)

private fun Element.verticalAlignment(): BookDocumentItemAlignment = when (documentStyle("vertical-align")) {
    "", "middle" -> BookDocumentItemAlignment.CENTER
    "bottom" -> BookDocumentItemAlignment.END
    else -> BookDocumentItemAlignment.START
}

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

private const val CONTENT_BEYOND_TEXT = "img, ul, ol, table, pre, hr, figure, details, [data-katari-unsupported]"
private const val MAX_COLUMN_EM = 200f

private fun String.toTableScope(): BookDocumentTableCellScope? = when (trim().lowercase()) {
    "row" -> BookDocumentTableCellScope.ROW
    "col" -> BookDocumentTableCellScope.COLUMN
    "rowgroup" -> BookDocumentTableCellScope.ROW_GROUP
    "colgroup" -> BookDocumentTableCellScope.COLUMN_GROUP
    else -> null
}
