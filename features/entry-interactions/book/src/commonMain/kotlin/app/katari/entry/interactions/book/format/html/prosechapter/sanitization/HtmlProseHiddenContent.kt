package app.katari.entry.interactions.book.format.html.prosechapter.sanitization

import app.katari.entry.interactions.book.format.html.prosechapter.style.documentStyle
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

/**
 * Removes what the page's styles keep out of a reader's sight. Sites hide text this way, often to trip up copying; it
 * isn't part of the chapter. Invisible text goes only where it is itself invisible, since what is inside an invisible
 * element can be shown again. A body that hides everything waits for a script to show it, so it counts as shown.
 */
internal fun Element.removeHiddenContent() {
    getAllElements().filter { it !== this && it.documentStyle("display") == "none" }.forEach(Element::remove)
    val visibility = HashMap<Element, Boolean>()
    getAllElements().forEach { element ->
        val visible = when (element.documentStyle("visibility").takeUnless { element === this }) {
            null, "" -> element.parent()?.let(visibility::get) ?: true
            "hidden", "collapse" -> false
            else -> true
        }
        visibility[element] = visible
        if (!visible && element.normalName() == "img") element.remove()
    }
    val textless = HashMap<Element, Boolean>()
    getAllElements().forEach { element ->
        val sized = if (element === this) "" else element.documentStyle("font-size")
        textless[element] = if (sized.isEmpty()) element.parent()?.let(textless::get) ?: false else sized == "0em"
        if (textless[element] == true || visibility[element] == false) {
            element.childNodes().filterIsInstance<TextNode>().forEach(TextNode::remove)
        }
    }
}
