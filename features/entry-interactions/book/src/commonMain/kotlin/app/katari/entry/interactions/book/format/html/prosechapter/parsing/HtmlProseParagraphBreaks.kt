package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.util.Collections
import java.util.IdentityHashMap

/**
 * Many web novel sites separate paragraphs with blank lines, `<br>` and `&nbsp;`, instead of or on top of `<p>`. A run
 * of them among sibling nodes that leaves at least one line blank ends a paragraph, however long it is. A `<br>` that
 * only ends a line of text leaves none, and stays a line break inside the paragraph.
 */
internal class HtmlProseParagraphBreaks private constructor(
    private val blankLines: Map<Node, Int>,
    private val breakNodes: Set<Node>,
) {
    val isEmpty: Boolean
        get() = blankLines.isEmpty()

    /** Whether [node] is the first node of a paragraph break. */
    fun startsBreak(node: Node): Boolean = node in blankLines

    /** The blank lines a browser leaves at the break [node] starts. */
    fun blankLinesAt(node: Node): Int = blankLines[node] ?: 0

    /** Whether [node] belongs to a paragraph break, so it is not part of either paragraph's text. */
    fun inBreak(node: Node): Boolean = node in breakNodes

    companion object {
        val None = HtmlProseParagraphBreaks(emptyMap(), emptySet())

        fun of(siblings: List<Node>): HtmlProseParagraphBreaks {
            val blankLines = IdentityHashMap<Node, Int>()
            val members: MutableSet<Node> = Collections.newSetFromMap(IdentityHashMap())
            var lineHasContent = false
            var index = 0
            while (index < siblings.size) {
                if (!siblings[index].isBlankInline()) {
                    lineHasContent = !siblings[index].standsOnItsOwn()
                    index++
                    continue
                }
                val run = siblings.subList(index, siblings.size).takeWhile(Node::isBlankInline)
                index += run.size
                val endsLine = index == siblings.size || siblings[index].standsOnItsOwn()
                val lastBreak = run.indexOfLast { it.lineBreaks() > 0 }
                val spaceFillsLastLine = endsLine && run.drop(lastBreak + 1).any(Node::holdsLineOpen)
                val lines = run.sumOf(Node::lineBreaks) + (if (spaceFillsLastLine) 1 else 0) -
                    (if (lineHasContent) 1 else 0)
                if (lines > 0) {
                    val first = if (lineHasContent) run.indexOfFirst { it.lineBreaks() > 0 } else 0
                    blankLines[run[first]] = lines
                    members += run.subList(first, if (endsLine) run.size else lastBreak + 1)
                }
            }
            return HtmlProseParagraphBreaks(blankLines, members)
        }
    }
}

/** The blank lines a browser draws for [this] element, which holds no text or picture. */
internal fun Element.blankLines(): Int {
    if (normalName() in ELEMENTS_BLANK_WITHOUT_LINES) return 0
    val breaks = HtmlProseParagraphBreaks.of(childNodes())
    return childNodes().sumOf { node ->
        breaks.blankLinesAt(node) + if (node is Element && node.isBlockElement()) node.blankLines() else 0
    }
}

private val ELEMENTS_BLANK_WITHOUT_LINES = setOf("table", "ol", "ul", "dl", "figure", "details")

// The parser makes a picture a block of its own, but in the source it stands on a line as a word does.
private fun Node.standsOnItsOwn(): Boolean = this is Element && isBlockElement() && normalName() != "img"

private fun Node.isBlankInline(): Boolean = when (this) {
    is TextNode -> wholeText.isBlankText()
    is Element -> !isBlockElement() && select("img").isEmpty() && text().isBlankText()
    else -> true
}

private fun Node.lineBreaks(): Int = if (this is Element) select("br").size else 0

/** Whether a line with only [this] node on it is as tall as any other, as non-breaking spaces make it. */
private fun Node.holdsLineOpen(): Boolean = when (this) {
    is TextNode -> wholeText
    is Element -> wholeText()
    else -> ""
}.any { it !in COLLAPSIBLE_SPACES }

// Sites pad blank lines with non-breaking and zero-width spaces, which jsoup doesn't count as whitespace.
private fun String.isBlankText(): Boolean = all { it.isWhitespace() || it == '\u200B' || it == '\uFEFF' }

private const val COLLAPSIBLE_SPACES = " \t\n\r\u000C"
