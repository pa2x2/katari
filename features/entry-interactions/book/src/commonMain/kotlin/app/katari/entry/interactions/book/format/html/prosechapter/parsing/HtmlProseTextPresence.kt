package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import org.jsoup.nodes.Element
import org.jsoup.nodes.NodeIterator
import org.jsoup.nodes.TextNode

/**
 * Whether [Element.text] of [this] is anything but spaces. Stops at the first character that shows, where building the
 * text of a whole chapter to ask this about each of its paragraphs takes seconds.
 */
internal fun Element.holdsText(): Boolean = NodeIterator(this, TextNode::class.java).asSequence().any { node ->
    node.wholeText.any { !it.isWhitespace() && it !in CHARACTERS_LEFT_OUT_OF_TEXT }
}

// The zero-width space and the soft hyphen, which jsoup drops from an element's text
private const val CHARACTERS_LEFT_OUT_OF_TEXT = "\u200B\u00AD"
