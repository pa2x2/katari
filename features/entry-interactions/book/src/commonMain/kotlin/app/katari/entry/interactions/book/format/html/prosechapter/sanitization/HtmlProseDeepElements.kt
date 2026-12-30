package app.katari.entry.interactions.book.format.html.prosechapter.sanitization

import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseChapterContract
import app.katari.entry.interactions.book.format.html.prosechapter.parsing.isBlockElement
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

/**
 * Brings elements nested deeper than the parser follows up to the deepest level it does. Pages that never close their
 * tags nest every paragraph inside the one before it, so a block element that comes up stays a block, after the text
 * that preceded it inside its parent.
 */
internal fun Element.flattenDeepElements() {
    val pending = ArrayDeque(listOf(this to 0))
    while (pending.isNotEmpty()) {
        val (element, depth) = pending.removeLast()
        if (depth < HtmlProseChapterContract.MAX_DOM_DEPTH) {
            element.children().forEach { pending.addLast(it to depth + 1) }
        } else if (element.childrenSize() > 0) {
            element.replaceWithFlatElements()
        }
    }
}

private fun Element.replaceWithFlatElements() {
    val parent = checkNotNull(parent())
    val index = siblingIndex()
    remove()
    val flat = mutableListOf<Node>()
    val nodes = ArrayDeque<Node>()
    var current = this
    fun open(element: Element, content: List<Node>) {
        current = element
        flat.add(element)
        content.asReversed().forEach(nodes::addFirst)
        element.empty()
    }
    open(this, childNodes().toList())
    while (nodes.isNotEmpty()) {
        val node = nodes.removeFirst()
        when {
            node !is Element || node.childNodeSize() == 0 -> current.appendChild(node)
            node.isBlockElement() -> open(node, node.childNodes().toList())
            else -> node.childNodes().toList().asReversed().forEach(nodes::addFirst)
        }
    }
    parent.insertChildren(index, flat)
}
