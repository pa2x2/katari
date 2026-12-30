package app.katari.entry.interactions.book.format.html.prosechapter.style

import app.katari.entry.interactions.book.format.html.prosechapter.css.DOCUMENT_STYLE_ATTRIBUTE_PREFIX
import org.jsoup.nodes.Element

/** Whether any item of [this] list has a marker. */
internal fun Element.showsListMarkers(): Boolean =
    children().any { it.normalName() == "li" && it.listMarker(ordinal = 1) != null }

/** The number of each item of [this] list, which its `start` and the items' `value` attributes set. */
internal fun Element.listOrdinals(): Map<Element, Int> = buildMap {
    var next = attr("start").trim().toIntOrNull() ?: 1
    children().filter { it.normalName() == "li" }.forEach { item ->
        val ordinal = item.attr("value").trim().toIntOrNull() ?: next
        put(item, ordinal)
        next = ordinal + 1
    }
}

/** The bullet or number `list-style-type` gives [this] item, the [ordinal]th of its list, or null for none. */
internal fun Element.listMarker(ordinal: Int): String? {
    if (documentStyle("display").let { it.isNotEmpty() && it != "list-item" }) return null
    val type = (sequenceOf(this) + parents().asSequence())
        .map { it.attr("${DOCUMENT_STYLE_ATTRIBUTE_PREFIX}list-style-type").trim() }
        .firstOrNull(String::isNotEmpty) ?: "disc"
    if (type.length >= 2 && type.first() == type.last() && type.first() in "\"'") {
        return type.substring(1, type.length - 1).trim().takeIf(String::isNotEmpty)
    }
    return when (type.lowercase()) {
        "none" -> null
        "disc" -> "•"
        "circle" -> "◦"
        "square" -> "▪"
        "decimal-leading-zero" -> "${ordinal.toString().padStart(2, '0')}."
        "lower-alpha", "lower-latin" -> "${ordinal.toLetters('a')}."
        "upper-alpha", "upper-latin" -> "${ordinal.toLetters('A')}."
        "lower-roman" -> "${ordinal.toRoman().lowercase()}."
        "upper-roman" -> "${ordinal.toRoman()}."
        else -> "$ordinal."
    }
}

// Letters and Roman numerals can't count below one or without end; numbers stand in there, as in a browser
private fun Int.toLetters(first: Char): String {
    if (this < 1) return toString()
    var value = this
    return buildString {
        while (value > 0) {
            value -= 1
            insert(0, first + value % LATIN_LETTERS)
            value /= LATIN_LETTERS
        }
    }
}

private fun Int.toRoman(): String {
    if (this !in 1..MAX_ROMAN) return toString()
    var value = this
    return buildString {
        ROMAN_NUMERALS.forEach { (amount, numeral) ->
            while (value >= amount) {
                append(numeral)
                value -= amount
            }
        }
    }
}

private const val LATIN_LETTERS = 26
private const val MAX_ROMAN = 3_999
private val ROMAN_NUMERALS = listOf(
    1_000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
    50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
)
