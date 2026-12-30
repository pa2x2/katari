package app.katari.entry.interactions.book.format.html.prosechapter.css

import org.jsoup.nodes.Element

/**
 * What the presentational attributes and elements of older HTML ask for, as declarations every style sheet of the
 * book overrides.
 */
internal fun Element.presentationalHints(): List<CssDeclaration> = buildList {
    fun hint(property: String, value: String?) {
        if (!value.isNullOrBlank()) add(CssDeclaration(property, value.trim(), important = false))
    }
    val tag = normalName()
    val align = attr("align").trim().lowercase()
    when (tag) {
        "p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "td", "th", "tr", "caption" -> hint("text-align", align)
        "img" -> if (align == "left" || align == "right") hint("float", align)
        "table", "hr" -> {
            if (align in setOf("left", "center")) hint("margin-right", "auto")
            if (align in setOf("right", "center")) hint("margin-left", "auto")
            // A rule sits in the middle unless it is told otherwise
            if (align == "left") hint("margin-left", "0")
            if (align == "right") hint("margin-right", "0")
        }
        "font" -> {
            hint("color", attr("color"))
            hint("font-family", attr("face"))
            hint("font-size", attr("size").trim().fontElementSize())
        }
        "ol", "ul", "li" -> hint("list-style-type", attr("type").listStyleType())
    }
    if (tag in SIZED_ELEMENTS) hint("width", attr("width").htmlLength())
    if (tag == "img") hint("height", attr("height").htmlLength())
    if (tag in FILLED_ELEMENTS) hint("background-color", attr("bgcolor"))
    if (tag in setOf("tr", "td", "th")) hint("vertical-align", attr("valign").trim().lowercase())
    if (tag == "table" && hasAttr("border")) hint("border", tableBorder())
    if (tag == "td" || tag == "th") {
        val table = closest("table") ?: return@buildList
        if (table.hasAttr("border")) hint("border", table.tableBorder().replaceBefore(' ', "1px"))
        hint("padding", table.attr("cellpadding").htmlLength())
    }
}

private fun Element.tableBorder(): String {
    val width = attr("border").trim().toIntOrNull() ?: 1
    return if (width == 0) "none" else "${width}px solid"
}

// 1 to 7, or steps from 3 with a sign
private fun String.fontElementSize(): String? {
    val number = toIntOrNull() ?: return null
    val step = if (startsWith('+') || startsWith('-')) 3 + number else number
    return FONT_ELEMENT_SIZES[step.coerceIn(1, FONT_ELEMENT_SIZES.size) - 1]
}

private fun String.listStyleType(): String? = when (trim()) {
    "1" -> "decimal"
    "a" -> "lower-alpha"
    "A" -> "upper-alpha"
    "i" -> "lower-roman"
    "I" -> "upper-roman"
    else -> trim().lowercase().takeIf { it in setOf("disc", "circle", "square", "none") }
}

// "300", "300px" and "50%"
private fun String.htmlLength(): String? {
    val value = trim().removeSuffix("px")
    return if (value.toFloatOrNull() != null) "${value}px" else value.takeIf { it.endsWith('%') }
}

private val SIZED_ELEMENTS = setOf("table", "td", "th", "hr", "img")
private val FILLED_ELEMENTS = setOf("table", "tr", "td", "th")
private val FONT_ELEMENT_SIZES =
    listOf("x-small", "small", "medium", "large", "x-large", "xx-large", "xxx-large")
