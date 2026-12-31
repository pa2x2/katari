package app.katari.entry.interactions.book.format.html.prosechapter.sanitization

import app.katari.entry.interactions.book.format.html.prosechapter.css.DOCUMENT_STYLE_ATTRIBUTE_PREFIX
import app.katari.entry.interactions.book.format.html.prosechapter.parsing.holdsText
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentStyle
import org.jsoup.nodes.Element

internal const val TABLE_CAPTION_ATTRIBUTE = "data-katari-table-caption"
internal const val TABLE_CAPTION_ABOVE = "above"
internal const val TABLE_CAPTION_BELOW = "below"

/**
 * Moves the captions of the tables in [this] body out of them, next to the border around each table that its caption
 * lies outside of. [TABLE_CAPTION_ATTRIBUTE] tells the parser on which side.
 */
internal fun Element.liftTableCaptions() = select("table").forEach { table ->
    val caption = table.children().firstOrNull { it.normalName() == "caption" } ?: return@forEach
    caption.remove()
    if (!caption.holdsText() && caption.selectFirst("img") == null) return@forEach
    val below = caption.documentStyle("caption-side").ifEmpty { table.documentStyle("caption-side") } == "bottom"
    val margin = if (below) "margin-bottom" else "margin-top"
    table.documentStyle(margin).takeIf(String::isNotEmpty)?.let { outside ->
        caption.attr("$DOCUMENT_STYLE_ATTRIBUTE_PREFIX$margin", outside)
        table.removeAttr("$DOCUMENT_STYLE_ATTRIBUTE_PREFIX$margin")
    }
    table.attr(TABLE_CAPTION_ATTRIBUTE, if (below) TABLE_CAPTION_BELOW else TABLE_CAPTION_ABOVE)
    if (below) table.after(caption) else table.before(caption)
}

/**
 * Leaves every cell of the tables in [this] body with what is drawn for it: the background of its row, and one line
 * between two cells that both have a border there. The reader draws cells against each other, as `border-collapse`
 * does, since the gaps pages leave between them by default come from old browsers and not from the page's look.
 */
internal fun Element.simplifyTableCells() = select("table").forEach { table ->
    val rows = table.select("tr").filter { it.closest("table") === table }
    val taken = HashMap<Pair<Int, Int>, Element>()
    rows.forEachIndexed { rowIndex, row ->
        var column = 0
        val cells = row.children().filter { it.normalName() == "td" || it.normalName() == "th" }
        cells.forEach { cell ->
            while ((rowIndex to column) in taken) column++
            val columnSpan = cell.attr("colspan").toIntOrNull()?.coerceIn(1, MAX_SPAN) ?: 1
            val rowSpan = cell.attr("rowspan").toIntOrNull()?.coerceIn(1, MAX_SPAN) ?: 1
            for (rowOffset in 0 until minOf(rowSpan, rows.size - rowIndex)) {
                for (columnOffset in 0 until columnSpan) taken[rowIndex + rowOffset to column + columnOffset] = cell
            }
            cell.takeRowBackground(row)
            val above = taken[rowIndex - 1 to column]
            val before = taken[rowIndex to column - 1]
            cell.dropBorder("top", above ?: table, drawnSide = if (above != null) "bottom" else "top")
            cell.dropBorder("left", before ?: table, drawnSide = if (before != null) "right" else "left")
            if (rowIndex + rowSpan >= rows.size) cell.dropBorder("bottom", table, drawnSide = "bottom")
            if (cell === cells.last()) cell.dropBorder("right", table, drawnSide = "right")
            column += columnSpan
        }
    }
}

private fun Element.takeRowBackground(row: Element) {
    if (documentStyle(BACKGROUND).let { it.isNotEmpty() && it != "transparent" }) return
    val group = row.parent()?.takeUnless { it.normalName() == "table" }
    val background = listOfNotNull(row, group).map { it.documentStyle(BACKGROUND) }.firstOrNull(String::isNotEmpty)
    if (background != null) attr("$DOCUMENT_STYLE_ATTRIBUTE_PREFIX$BACKGROUND", background)
}

/** Drops the border on [side] where [neighbour] has one on its [drawnSide], which is the same line. */
private fun Element.dropBorder(side: String, neighbour: Element, drawnSide: String) {
    if (hasBorder(side) && neighbour.hasBorder(drawnSide)) {
        attr("${DOCUMENT_STYLE_ATTRIBUTE_PREFIX}border-$side-style", "none")
    }
}

private fun Element.hasBorder(side: String): Boolean =
    documentStyle("border-$side-style") !in NO_BORDER && !documentStyle("border-$side-width").matches(ZERO)

private const val BACKGROUND = "background-color"
private const val MAX_SPAN = 200
private val NO_BORDER = setOf("", "none", "hidden")
private val ZERO = Regex("0(px|em)?")
