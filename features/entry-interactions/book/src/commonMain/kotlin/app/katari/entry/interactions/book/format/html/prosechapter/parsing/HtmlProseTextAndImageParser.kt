package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

internal fun HtmlProseBlockParser.addTextAndImageBlocks(
    element: Element,
    role: BookDocumentBlockRole,
    style: BookDocumentStyle,
    inheritedFragments: List<String>,
    destination: MutableList<HtmlProseParsedBlock>,
): Boolean {
    val images = element.select("img")
    // A heading broken over several lines stays one heading.
    val paragraphBreaks = if (role.kind == BookDocumentBlockKind.HEADING) {
        HtmlProseParagraphBreaks.None
    } else {
        HtmlProseParagraphBreaks.of(element.childNodes())
    }
    if (images.isEmpty() && paragraphBreaks.isEmpty) {
        return addTextBlock(element.childNodes(), element, role, style, inheritedFragments, destination)
    }
    val start = destination.size
    var blankLinesAbove = 0
    val blankLinesBelow = mutableMapOf<Int, Int>()
    val emittedImages = mutableSetOf<Element>()
    val inlineNodes = mutableListOf<Node>()
    var assignedElementFragments = false
    var added = false
    val pendingFragments = linkedSetOf<String>()

    fun ownedFragments(): List<String> = pendingFragments.toList() +
        if (assignedElementFragments) emptyList() else inheritedFragments + element.fragments()
    fun flushText() {
        val textAdded = addTextBlock(
            nodes = inlineNodes.toList(),
            element = element,
            role = role,
            style = style,
            inheritedFragments = ownedFragments(),
            destination = destination,
            includeElementFragments = !assignedElementFragments,
        )
        if (textAdded) {
            assignedElementFragments = true
            pendingFragments.clear()
        } else {
            inlineNodes.filterIsInstance<Element>().forEach { node ->
                node.getAllElements().forEach { pendingFragments += it.fragments() }
            }
        }
        added = added || textAdded
        inlineNodes.clear()
    }
    element.childNodes().forEach { node ->
        if (paragraphBreaks.startsBreak(node)) {
            flushText()
            val lines = paragraphBreaks.blankLinesAt(node)
            if (destination.size > start) blankLinesBelow[destination.lastIndex] = lines else blankLinesAbove = lines
        }
        if (paragraphBreaks.inBreak(node)) {
            (node as? Element)?.getAllElements()?.forEach { pendingFragments += it.fragments() }
            return@forEach
        }
        val isolatedImages = (node as? Element)?.let { child ->
            when {
                child.normalName() == "img" -> listOf(child)
                child.text().isBlank() -> child.select("img")
                else -> emptyList()
            }
        }.orEmpty()
        if (isolatedImages.isEmpty()) {
            inlineNodes.add(node)
        } else {
            flushText()
            isolatedImages.forEach { image ->
                val imageAdded = addFigureBlock(image, style, ownedFragments(), destination)
                if (imageAdded) {
                    assignedElementFragments = true
                    pendingFragments.clear()
                }
                added = added || imageAdded
                emittedImages.add(image)
            }
        }
    }
    flushText()
    images.filterNot(emittedImages::contains).forEach { image ->
        added = addFigureBlock(image, style, ownedFragments(), destination) || added
        assignedElementFragments = true
    }
    destination.spaceSplitElement(start, style, blankLinesAbove, blankLinesBelow)
    return added
}
