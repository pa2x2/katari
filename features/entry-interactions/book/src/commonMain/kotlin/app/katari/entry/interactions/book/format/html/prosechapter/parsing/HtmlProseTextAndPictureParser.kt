package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

/** Adds the paragraphs and pictures of an element that holds no blocks, spaced as the one element they are. */
internal fun HtmlProseBlockParser.addTextElement(
    element: Element,
    role: BookDocumentBlockRole,
    style: BookDocumentStyle,
    inheritedFragments: List<String>,
    destination: MutableList<HtmlProseParsedBlock>,
): Boolean {
    // A heading broken over several lines stays one heading.
    val paragraphBreaks = if (role.kind == BookDocumentBlockKind.HEADING) {
        HtmlProseParagraphBreaks.None
    } else {
        HtmlProseParagraphBreaks.of(element.childNodes())
    }
    val fragments = HtmlProsePendingFragments(element.fragments() + inheritedFragments)
    val start = destination.size
    var blankLinesAbove = 0
    val blankLinesBelow = mutableMapOf<Int, Int>()
    val run = mutableListOf<Node>()
    fun flushRun() {
        addTextAndPictures(run.toList(), element, role, style, fragments, destination)
        run.clear()
    }
    element.childNodes().forEach { node ->
        if (paragraphBreaks.startsBreak(node)) {
            flushRun()
            val lines = paragraphBreaks.blankLinesAt(node)
            if (destination.size > start) blankLinesBelow[destination.lastIndex] = lines else blankLinesAbove = lines
        }
        if (paragraphBreaks.inBreak(node)) fragments.add(node) else run.add(node)
    }
    flushRun()
    fragments.leadToEndOf(destination, start)
    destination.spaceSplitElement(start, style, blankLinesAbove, blankLinesBelow)
    return destination.size > start
}

/**
 * Adds a run of text of [element], split where a picture stands between its words. A picture inside a link or another
 * inline element with text of its own comes after that text, which stays whole.
 */
internal fun HtmlProseBlockParser.addTextAndPictures(
    nodes: List<Node>,
    element: Element,
    role: BookDocumentBlockRole,
    style: BookDocumentStyle,
    fragments: HtmlProsePendingFragments,
    destination: MutableList<HtmlProseParsedBlock>,
) {
    val alongText = element.normalName() == "li" || element.text().isNotBlank()
    val text = mutableListOf<Node>()
    fun flushText() {
        if (addTextBlock(text.toList(), element, role, style, fragments.waiting, destination)) {
            fragments.taken()
        } else {
            text.forEach(fragments::add)
        }
        text.clear()
    }
    nodes.forEach { node ->
        val pictures = (node as? Element)?.select("img").orEmpty().filter { it.emojiText() == null }
        if (pictures.isEmpty() || (node as Element).text().isNotBlank()) text.add(node)
        if (pictures.isEmpty()) return@forEach
        flushText()
        fragments.add(node)
        pictures.forEach { picture ->
            addPicture(picture, alongText, style, fragments.waiting, destination)
            fragments.taken()
        }
    }
    flushText()
}
