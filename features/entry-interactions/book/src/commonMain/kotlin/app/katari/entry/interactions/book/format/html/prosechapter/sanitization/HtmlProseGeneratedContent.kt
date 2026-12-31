package app.katari.entry.interactions.book.format.html.prosechapter.sanitization

import app.katari.entry.interactions.book.format.html.prosechapter.css.CssPseudoElement
import app.katari.entry.interactions.book.format.html.prosechapter.css.DOCUMENT_STYLE_ATTRIBUTE_PREFIX
import app.katari.entry.interactions.book.format.html.prosechapter.css.HtmlProseCss
import app.katari.entry.interactions.book.format.html.prosechapter.css.cssComponents
import app.katari.entry.interactions.book.format.html.prosechapter.parsing.holdsText
import app.katari.entry.interactions.book.format.html.prosechapter.parsing.isBlockElement
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentStyle
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

/**
 * Puts the text style sheets add to [root]'s elements with `::before` and `::after` into the page, and wraps the first
 * letters they style, so the parser reads both as it reads any other element. Runs once every element has its styles,
 * since the added elements would change which selectors match.
 */
internal fun HtmlProseCss.addGeneratedContent(root: Element) {
    val pseudoElements = CssPseudoElement.entries.filter(::styles)
    root.getAllElements().forEach { element ->
        if (element.normalName() in ELEMENTS_WITHOUT_TEXT) return@forEach
        pseudoElements.forEach { pseudo ->
            when (pseudo) {
                CssPseudoElement.BEFORE -> generatedText(element, pseudo)?.let(element::prependChild)
                CssPseudoElement.AFTER -> generatedText(element, pseudo)?.let(element::appendChild)
                CssPseudoElement.FIRST_LETTER -> if (element.isBlockElement()) wrapFirstLetter(element)
            }
        }
    }
}

private fun HtmlProseCss.generatedText(element: Element, pseudo: CssPseudoElement): Element? {
    val generated = Element("span")
    if (!applyTo(generated, element, pseudo)) return null
    // Taken out of the text's flow, it decorates the page around the text
    if (generated.documentStyle("position") in setOf("absolute", "fixed")) return null
    val text = generated.attr("${DOCUMENT_STYLE_ATTRIBUTE_PREFIX}content").generatedText(element) ?: return null
    return generated.takeIf { text.any(Char::isReadable) }?.appendText(text)
}

private fun HtmlProseCss.wrapFirstLetter(element: Element) {
    val letter = Element("span")
    if (!applyTo(letter, element, CssPseudoElement.FIRST_LETTER)) return
    val text = element.firstText() ?: return
    val source = text.wholeText
    val start = source.indexOfFirst { !it.isWhitespace() }
    // Quotation marks and other punctuation before a first letter are styled with it
    val first = (start until source.length).firstOrNull { source[it].isLetterOrDigit() } ?: return
    val end = source.offsetByCodePoints(first, 1)
    text.replaceWith(letter.appendText(source.substring(start, end)))
    if (start > 0) letter.before(TextNode(source.substring(0, start)))
    if (end < source.length) letter.after(TextNode(source.substring(end)))
}

private fun Element.firstText(): TextNode? {
    childNodes().forEach { node ->
        when (node) {
            is TextNode -> if (!node.isBlank) return node
            is Element -> if (node.holdsText()) return node.takeUnless(Element::isBlockElement)?.firstText()
        }
    }
    return null
}

/** The text of a `content` value; null when it has none or asks for what only a laid-out page has, like counters. */
private fun String.generatedText(element: Element): String? {
    // What follows a slash is read out instead of the text
    val parts = cssComponents().takeWhile { it != "/" }
    return parts.map { part ->
        when {
            part.length >= 2 && part.first() == part.last() && part.first() in "\"'" ->
                part.substring(1, part.length - 1).withoutCssEscapes()
            part.startsWith("attr(", ignoreCase = true) -> element.attr(part.substring(5).removeSuffix(")").trim())
            part.equals("open-quote", ignoreCase = true) -> if (element.isNestedQuote()) "‘" else "“"
            part.equals("close-quote", ignoreCase = true) -> if (element.isNestedQuote()) "’" else "”"
            else -> return null
        }
    }.joinToString("")
}

private fun Element.isNestedQuote(): Boolean = parents().count { it.normalName() == "q" } % 2 == 1

private fun String.withoutCssEscapes(): String = CSS_ESCAPE.replace(this) { match ->
    val code = match.groupValues[1]
    when {
        code.isEmpty() -> match.groupValues[2]
        else -> code.toInt(16).takeIf { it in 1..Character.MAX_CODE_POINT }?.let(Character::toString).orEmpty()
    }
}

// Icon fonts draw their icons for private-use characters, which show as empty boxes in any other font
private fun Char.isReadable(): Boolean = !isWhitespace() && category != CharCategory.PRIVATE_USE

private val ELEMENTS_WITHOUT_TEXT = setOf("img", "br", "hr")
private val CSS_ESCAPE = Regex("""\\(?:([0-9a-fA-F]{1,6})\s?|(.))""")
