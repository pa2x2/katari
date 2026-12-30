package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyle
import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyleRange
import app.katari.entry.interactions.book.document.model.BookDocumentLink
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.model.BookDocumentRichText
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.document.model.BookDocumentTextRange
import app.katari.entry.interactions.book.document.model.toBookDocumentLinkTarget
import app.katari.entry.interactions.book.format.html.prosechapter.css.parseCssLength
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.BOOK_RESOURCE_FRAGMENT_ATTRIBUTE
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.BOOK_RESOURCE_ID_ATTRIBUTE
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.BOOK_RESOURCE_REFERENCE_ATTRIBUTE
import app.katari.entry.interactions.book.format.html.prosechapter.style.BookDocumentTextDecoration
import app.katari.entry.interactions.book.format.html.prosechapter.style.declaredFontSizeEm
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentInlineStyle
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentStyle
import app.katari.entry.interactions.book.format.html.prosechapter.style.textDecorations
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

internal data class HtmlProseInlineFragment(
    val text: String,
    val links: List<BookDocumentLink>,
    val inlineStyles: List<BookDocumentInlineStyleRange>,
    val anchors: Map<String, Int>,
) {
    fun toRichText(start: Int = 0): BookDocumentRichText = BookDocumentRichText(
        text = text,
        range = BookDocumentTextRange(start, start + text.length),
        links = links,
        inlineStyles = inlineStyles,
    )

    fun withParagraphTerminator(): HtmlProseInlineFragment {
        val trimmed = trimEnd()
        return trimmed.copy(text = trimmed.text + "\n\n")
    }

    fun trim(): HtmlProseInlineFragment {
        val start = text.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: text.length
        val end = text.indexOfLast { !it.isWhitespace() }.let { if (it < start) start else it + 1 }
        return slice(start, end)
    }

    private fun trimEnd(): HtmlProseInlineFragment {
        val end = text.indexOfLast { !it.isWhitespace() }.let { if (it < 0) 0 else it + 1 }
        return slice(0, end)
    }

    private fun slice(start: Int, end: Int): HtmlProseInlineFragment {
        val boundedStart = start.coerceIn(0, text.length)
        val boundedEnd = end.coerceIn(boundedStart, text.length)
        return HtmlProseInlineFragment(
            text = text.substring(boundedStart, boundedEnd),
            links = links.mapNotNull { link ->
                val clippedStart = maxOf(link.start, boundedStart)
                val clippedEnd = minOf(link.endExclusive, boundedEnd)
                if (clippedEnd <= clippedStart) {
                    null
                } else {
                    BookDocumentLink(
                        start = clippedStart - boundedStart,
                        endExclusive = clippedEnd - boundedStart,
                        target = link.target,
                    )
                }
            },
            inlineStyles = inlineStyles.mapNotNull { style ->
                style.clipped(boundedStart, boundedEnd)?.let {
                    it.copy(start = it.start - boundedStart, endExclusive = it.endExclusive - boundedStart)
                }
            },
            anchors = anchors.mapValues { (_, offset) ->
                (offset - boundedStart).coerceIn(0, boundedEnd - boundedStart)
            },
        )
    }
}

/**
 * Reads the text of one block. [element] is the one the text belongs to, whose link and lines through the text reach
 * into it, and [style] the block's. With [keepsBlankLines] off, a run of line breaks is a single one.
 */
internal class HtmlProseInlineParser(
    private val element: Element,
    private val style: BookDocumentStyle,
    private val preserveWhitespace: Boolean,
    private val keepsBlankLines: Boolean,
) {
    private val text = StringBuilder()
    private val links = mutableListOf<BookDocumentLink>()
    private val styles = mutableListOf<BookDocumentInlineStyleRange>()
    private val anchors = linkedMapOf<String, Int>()

    // What stands between the text so far and the next character, which only then is known to follow
    private var whitespacePending = false
    private val fixedSpacesPending = StringBuilder()
    private var lineBreaksPending = 0

    fun parse(nodes: List<Node>): HtmlProseInlineFragment {
        val ancestors = listOf(element) + element.parents()
        val decorations = ancestors.flatMapTo(mutableSetOf(), Element::textDecorations)
        nodes.forEach { appendNode(it, InlineContext(style.fontSizeScale, decorations)) }
        if (text.isNotEmpty()) {
            if (decorations.isNotEmpty()) {
                val drawn = BookDocumentInlineStyle(
                    underline = BookDocumentTextDecoration.UNDERLINE in decorations,
                    strikethrough = BookDocumentTextDecoration.STRIKETHROUGH in decorations,
                )
                styles.add(0, BookDocumentInlineStyleRange(0, text.length, drawn))
            }
            // A link around whole paragraphs is a block of its own by now
            ancestors.firstNotNullOfOrNull(Element::bookDocumentLinkTarget)
                ?.takeIf { links.isEmpty() }
                ?.let { links += BookDocumentLink(0, text.length, it) }
        }
        return HtmlProseInlineFragment(text.toString(), links, styles, anchors).trim()
    }

    private class InlineContext(val fontSizeEm: Float, val decorations: Set<BookDocumentTextDecoration>)

    private fun appendNode(node: Node, around: InlineContext) {
        when (node) {
            is TextNode -> appendText(node.wholeText)
            is Element -> appendElement(node, around)
            else -> node.childNodes().forEach { appendNode(it, around) }
        }
    }

    private fun appendElement(element: Element, around: InlineContext) {
        if (element.normalName() == "img") {
            element.emojiText()?.let(::appendText)
            return
        }
        if (element.isBlockElement()) breakLine(element.leavesBlankLine("margin-top"))
        element.fragments().forEach { fragment -> anchors.putIfAbsent(fragment, text.length) }
        if (element.normalName() == "br") {
            breakLine(leavesBlankLine = lineBreaksPending > 0)
            return
        }
        if (element.text().isNotBlank()) appendPendingSpace()
        val start = text.length
        val inside = InlineContext(
            fontSizeEm = element.declaredFontSizeEm() ?: around.fontSizeEm,
            decorations = around.decorations + element.textDecorations(),
        )
        val firstNestedStyle = styles.size
        if (element.normalName() == "ruby") {
            appendRuby(element, inside)
        } else {
            element.childNodes().forEach { appendNode(it, inside) }
        }
        val end = text.length
        if (end > start) {
            element.bookDocumentLinkTarget()?.let { target -> links += BookDocumentLink(start, end, target) }
            element.documentInlineStyle(style.fontSizeScale, inside.fontSizeEm, inside.decorations)?.let { own ->
                styles.add(firstNestedStyle, BookDocumentInlineStyleRange(start, end, own))
            }
        }
        if (element.isBlockElement()) breakLine(element.leavesBlankLine("margin-bottom"))
    }

    private fun breakLine(leavesBlankLine: Boolean) {
        whitespacePending = false
        fixedSpacesPending.clear()
        lineBreaksPending = maxOf(lineBreaksPending, if (leavesBlankLine && keepsBlankLines) 2 else 1)
    }

    private fun Element.leavesBlankLine(margin: String): Boolean =
        (parseCssLength(documentStyle(margin))?.toEm() ?: 0f) >= BLANK_LINE_MARGIN_EM

    private fun appendPendingSpace() {
        if (text.isNotEmpty()) {
            val startsLine = lineBreaksPending > 0 || text.last() == '\n'
            repeat(lineBreaksPending) { text.append('\n') }
            when {
                // Spaces made not to collapse indent a line or widen a gap; a lone one reads as any other
                fixedSpacesPending.length > 1 || (startsLine && fixedSpacesPending.isNotEmpty()) ->
                    text.append(fixedSpacesPending)
                whitespacePending && !startsLine -> text.append(' ')
            }
        }
        whitespacePending = false
        fixedSpacesPending.clear()
        lineBreaksPending = 0
    }

    /**
     * Appends the base text of a ruby and gives each base the reading its `rt` follows it with, as a style range.
     * Bases are what comes before each `rt`: one reading over the whole word, or one per character. `rp` holds the
     * brackets that show a reading inline where ruby isn't drawn, which a drawn reading leaves out. A reading made only
     * of a mark over every character, such as `・`, is how web novels emphasise words, so it becomes an emphasis mark.
     */
    private fun appendRuby(ruby: Element, inside: InlineContext) {
        var baseStart = text.length
        ruby.childNodes().forEach { child ->
            when ((child as? Element)?.normalName()) {
                "rt", "rtc" -> {
                    val reading = child.text().trim()
                    val start = (baseStart until text.length).firstOrNull { !text[it].isWhitespace() }
                    if (reading.isNotEmpty() && start != null) styles += rubyStyle(start, text.length, reading)
                    baseStart = text.length
                }
                "rp" -> Unit
                // The spaces between a ruby's parts only lay out its source
                null -> if (child !is TextNode || child.wholeText.isNotBlank()) appendNode(child, inside)
                else -> appendNode(child, inside)
            }
        }
    }

    private fun rubyStyle(start: Int, end: Int, reading: String): BookDocumentInlineStyleRange {
        val base = text.substring(start, end).filterNot(Char::isWhitespace)
        val mark = reading.first().toString()
        val emphasis = mark in EMPHASIS_MARKS && reading.all { it == reading.first() } &&
            reading.length == base.length
        return BookDocumentInlineStyleRange(
            start,
            end,
            if (emphasis) BookDocumentInlineStyle(emphasisMark = mark) else BookDocumentInlineStyle(reading = reading),
        )
    }

    private fun appendText(value: String) {
        if (preserveWhitespace) {
            if (value.isEmpty()) return
            appendPendingSpace()
            text.append(value)
            return
        }
        value.forEach { character ->
            if (character.isWhitespace()) {
                whitespacePending = true
                if (character !in COLLAPSIBLE_SPACES) fixedSpacesPending.append(character)
            } else {
                appendPendingSpace()
                text.append(character)
            }
        }
    }
}

/** The emoji [this] picture shows, as sites draw them for browsers without one; null for any other picture. */
internal fun Element.emojiText(): String? = attr("alt").trim().takeIf { alt ->
    alt.codePoints().anyMatch { Character.getType(it) == Character.OTHER_SYMBOL.toInt() } &&
        alt.codePoints().allMatch { Character.getType(it) in EMOJI_CHARACTER_TYPES }
}

private val EMOJI_CHARACTER_TYPES = setOf(
    Character.OTHER_SYMBOL,
    Character.MODIFIER_SYMBOL,
    Character.FORMAT,
    Character.NON_SPACING_MARK,
).map(Byte::toInt)

// Paragraphs of a table cell or a heading, which hold one text each, stay as far apart as their margins put them
private const val BLANK_LINE_MARGIN_EM = 0.5f

// Marks web novels write as a reading over each character to emphasise a word
private val EMPHASIS_MARKS = setOf("・", "･", "﹅", "﹆", "•", "◦", "●", "○", "◉", "◎", "▲", "△")

private fun Element.bookDocumentLinkTarget(): BookDocumentLinkTarget? {
    val resourceId = attr(BOOK_RESOURCE_ID_ATTRIBUTE).trim()
    val fragment = attr(BOOK_RESOURCE_FRAGMENT_ATTRIBUTE).trim().takeIf(String::isNotEmpty)
    if (attr(BOOK_RESOURCE_REFERENCE_ATTRIBUTE) == "true" && fragment != null) {
        return BookDocumentLinkTarget.Reference(resourceId.takeIf(String::isNotEmpty), fragment)
    }
    if (resourceId.isNotEmpty()) {
        return BookDocumentLinkTarget.Resource(
            resourceId = resourceId,
            fragment = fragment,
        )
    }
    return attr("href").toBookDocumentLinkTarget()
}

internal fun Element.fragments(): List<String> = buildList {
    attr("id").trim().takeIf(String::isNotEmpty)?.let { add(it.take(256)) }
    if (normalName() == "a") {
        attr("name").trim().takeIf(String::isNotEmpty)?.let { name ->
            name.take(256).takeIf { it !in this }?.let(::add)
        }
    }
}
