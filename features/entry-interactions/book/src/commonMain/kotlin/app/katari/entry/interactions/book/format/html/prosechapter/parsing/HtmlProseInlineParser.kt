package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyle
import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyleRange
import app.katari.entry.interactions.book.document.model.BookDocumentLink
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.model.BookDocumentRichText
import app.katari.entry.interactions.book.document.model.BookDocumentTextRange
import app.katari.entry.interactions.book.document.model.toBookDocumentLinkTarget
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.BOOK_RESOURCE_FRAGMENT_ATTRIBUTE
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.BOOK_RESOURCE_ID_ATTRIBUTE
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.BOOK_RESOURCE_REFERENCE_ATTRIBUTE
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentInlineStyle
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

internal class HtmlProseInlineParser(
    private val preserveWhitespace: Boolean,
) {
    private val text = StringBuilder()
    private val links = mutableListOf<BookDocumentLink>()
    private val styles = mutableListOf<BookDocumentInlineStyleRange>()
    private val anchors = linkedMapOf<String, Int>()
    private var whitespacePending = false

    fun parse(nodes: List<Node>): HtmlProseInlineFragment {
        nodes.forEach(::appendNode)
        return HtmlProseInlineFragment(text.toString(), links, styles, anchors).trim()
    }

    private fun appendNode(node: Node) {
        when (node) {
            is TextNode -> appendText(node.wholeText)
            is Element -> appendElement(node)
            else -> node.childNodes().forEach(::appendNode)
        }
    }

    private fun appendElement(element: Element) {
        element.fragments().forEach { fragment -> anchors.putIfAbsent(fragment, text.length) }
        if (element.normalName() == "br") {
            whitespacePending = false
            if (text.isNotEmpty() && text.last() != '\n') text.append('\n')
            return
        }
        if (element.normalName() == "img") return

        if (!preserveWhitespace && whitespacePending && text.isNotEmpty() && element.text().isNotBlank()) {
            text.append(' ')
            whitespacePending = false
        }
        val start = text.length
        if (element.normalName() == "ruby") appendRuby(element) else element.childNodes().forEach(::appendNode)
        val end = text.length
        if (end <= start) return
        element.bookDocumentLinkTarget()?.let { target ->
            links += BookDocumentLink(start, end, target)
        }
        element.documentInlineStyle()?.let { style ->
            styles += BookDocumentInlineStyleRange(start, end, style)
        }
    }

    /**
     * Appends the base text of a ruby and gives each base the reading its `rt` follows it with, as a style range.
     * Bases are what comes before each `rt`: one reading over the whole word, or one per character. `rp` holds the
     * brackets that show a reading inline where ruby isn't drawn, which a drawn reading leaves out. A reading made only
     * of a mark over every character, such as `・`, is how web novels emphasise words, so it becomes an emphasis mark.
     */
    private fun appendRuby(ruby: Element) {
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
                null -> if (child !is TextNode || child.wholeText.isNotBlank()) appendNode(child)
                else -> appendNode(child)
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
            text.append(value)
            return
        }
        value.forEach { character ->
            if (character.isWhitespace()) {
                whitespacePending = true
            } else {
                if (whitespacePending && text.isNotEmpty() && text.last() != '\n') text.append(' ')
                whitespacePending = false
                text.append(character)
            }
        }
    }
}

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
