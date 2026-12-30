package app.katari.entry.interactions.book.format.html.prosechapter.sanitization

import app.katari.entry.interactions.book.format.html.prosechapter.css.DOCUMENT_STYLE_ATTRIBUTE_PREFIX
import app.katari.entry.interactions.book.format.html.prosechapter.parsing.HtmlProseParagraphBreaks
import app.katari.entry.interactions.book.format.html.prosechapter.parsing.isBlockElement
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentStyle
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * Rebuilds [this] body so blocks hold blocks or lines of text, never one inside the other the wrong way round, as a
 * browser does while it lays a page out. The parser can then take every element as what its name says: line breaks kept
 * by `white-space` become `<br>`, elements shown as blocks become blocks, and inline elements around paragraphs are
 * split where the paragraphs start and end.
 */
internal fun Element.normalizeFlow() {
    keepPreservedWhitespace(preserved = null)
    getAllElements().forEach { if (it !== this) it.matchNameToDisplay() }
    // Innermost first, so what splits out of an element is there when the one around it is looked at
    getAllElements().asReversed().forEach { element ->
        if (element === this || element.isBlockElement() || element.normalName() in UNSPLIT_ELEMENTS) return@forEach
        if (element.childNodes().any(Node::isParagraphLike)) {
            element.splitAroundBlocks()
        } else {
            element.splitAtParagraphBreaks()
        }
    }
}

/**
 * Turns the spaces and line breaks an element keeps into ones that stay without its `white-space`: a page whose
 * paragraphs are separated only by line breaks in its source then splits into them. `<pre>` keeps its own way.
 */
private fun Element.keepPreservedWhitespace(preserved: PreservedWhitespace?) {
    val own = when (documentStyle("white-space")) {
        "" -> preserved
        "pre-line" -> PreservedWhitespace.LINES
        "pre", "pre-wrap", "break-spaces" -> PreservedWhitespace.ALL
        else -> null
    }
    if (normalName() == "pre") {
        if (own != null) return
        tagName("div")
    }
    childNodes().toList().forEach { node ->
        when {
            node is Element -> node.keepPreservedWhitespace(own)
            node is TextNode && own != null && !node.isBlank -> node.replaceWithKeptWhitespace(own)
        }
    }
}

private enum class PreservedWhitespace { LINES, ALL }

private fun TextNode.replaceWithKeptWhitespace(preserved: PreservedWhitespace) {
    var text = wholeText.replace("\r\n", "\n")
    // The break after an opening tag and before a closing one belongs to the source, not to the text
    if (previousSibling() == null) text = text.removePrefix("\n")
    if (nextSibling() == null) text = text.trimEnd()
    val lines = text.split('\n').map { line ->
        when (preserved) {
            PreservedWhitespace.LINES -> line.trim(' ', '\t')
            PreservedWhitespace.ALL -> KEPT_SPACES.replace(line.replace("\t", "    ")) {
                "\u00A0".repeat(it.value.length)
            }
        }
    }
    if (lines.size == 1 && preserved == PreservedWhitespace.LINES) return
    lines.forEachIndexed { index, line ->
        if (index > 0) before(Element("br"))
        if (line.isNotEmpty()) before(TextNode(line))
    }
    remove()
}

private fun Element.matchNameToDisplay() {
    when (documentStyle("display").substringBefore(' ')) {
        "block", "flex", "grid", "table", "list-item", "flow-root" -> if (normalName() in NEUTRAL_INLINE) tagName("div")
        "inline-block", "inline-flex", "inline-grid", "inline-table" ->
            if (normalName() in NEUTRAL_INLINE && childNodes().any(Node::isParagraphLike)) tagName("div")
        "inline", "contents" -> if (normalName() in NEUTRAL_BLOCKS) tagName("span")
    }
}

/**
 * Splits this inline element around the blocks in it: lines of text before the first and after the last stay inline,
 * where they may run on from the text around the element, and what is between becomes a block of the element's style.
 */
private fun Element.splitAroundBlocks() {
    val nodes = childNodes().toList()
    val first = nodes.indexOfFirst(Node::isParagraphLike)
    val last = nodes.indexOfLast(Node::isParagraphLike)
    splitInto(
        listOf(
            shallowClone() to nodes.subList(0, first),
            blockOfSameText() to nodes.subList(first, last + 1),
            shallowClone() to nodes.subList(last + 1, nodes.size),
        ),
    )
}

/** Splits this inline element where blank lines in it end a paragraph, and leaves them between its parts. */
private fun Element.splitAtParagraphBreaks() {
    val nodes = childNodes().toList()
    val breaks = HtmlProseParagraphBreaks.of(nodes)
    if (breaks.isEmpty || nodes.none { !breaks.inBreak(it) }) return
    val parts = mutableListOf<Pair<Element?, MutableList<Node>>>()
    nodes.forEach { node ->
        val inBreak = breaks.inBreak(node)
        if (parts.isEmpty() || (parts.last().first == null) != inBreak) {
            parts += (if (inBreak) null else shallowClone()) to mutableListOf()
        }
        parts.last().second += node
    }
    splitInto(parts)
}

/** Replaces this element with [parts], each a wrapper around its nodes or, without one, the nodes themselves. */
private fun Element.splitInto(parts: List<Pair<Element?, List<Node>>>) {
    empty()
    var identified = false
    parts.filter { (_, nodes) -> nodes.isNotEmpty() }.forEach { (wrapper, nodes) ->
        if (wrapper == null) {
            nodes.forEach { before(it) }
        } else {
            if (identified) wrapper.removeAttr("id").removeAttr("name")
            identified = true
            nodes.forEach { wrapper.appendChild(it) }
            before(wrapper)
        }
    }
    remove()
}

// The room, borders and background an inline element draws around its lines don't go around the blocks in it.
private fun Element.blockOfSameText(): Element = shallowClone().tagName("div").apply {
    attributes().asList().map { it.key }
        .filter { key ->
            val property = key.removePrefix(DOCUMENT_STYLE_ATTRIBUTE_PREFIX)
            property != key && (property in INLINE_ONLY_STYLES || INLINE_BOX_STYLES.any(property::startsWith))
        }
        .forEach(::removeAttr)
}

private fun Node.isParagraphLike(): Boolean = this is Element && isBlockElement()

private val NEUTRAL_INLINE = setOf("span", "font", "label", "time", "small", "big", "b", "strong", "i", "em")
private val NEUTRAL_BLOCKS = setOf("div", "p", "section", "article")

// A ruby's parts belong together, and a line break has no parts
private val UNSPLIT_ELEMENTS = setOf("ruby", "rt", "rtc", "rp", "rb", "br", "summary")

private val INLINE_BOX_STYLES = listOf("margin-", "padding-", "border-", "background-")
private val INLINE_ONLY_STYLES =
    setOf("display", "vertical-align", "float", "width", "min-width", "max-width", "height", "max-height", "box-shadow")
private val KEPT_SPACES = Regex("^ +| {2,}")
