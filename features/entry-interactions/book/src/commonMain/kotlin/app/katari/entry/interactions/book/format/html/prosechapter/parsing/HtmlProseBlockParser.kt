package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentBoxStyle
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseChapterContract
import app.katari.entry.interactions.book.format.html.prosechapter.css.parseCssLength
import app.katari.entry.interactions.book.format.html.prosechapter.style.clearsFloats
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentBoxStyle
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentFloat
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentStyle
import app.katari.entry.interactions.book.format.html.prosechapter.style.framed
import app.katari.entry.interactions.book.format.html.prosechapter.style.insideFloat
import app.katari.entry.interactions.book.format.html.prosechapter.style.listMarker
import app.katari.entry.interactions.book.format.html.prosechapter.style.listOrdinals
import app.katari.entry.interactions.book.format.html.prosechapter.style.resolvedFor
import app.katari.entry.interactions.book.format.html.prosechapter.style.sideBySideLayout
import app.katari.entry.interactions.book.format.html.prosechapter.style.withoutSpacing
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

internal class HtmlProseBlockParser(
    private val context: HtmlProseParsingContext,
) {
    private val listOrdinals = HashMap<Element, Int>()
    private var nestedContents = 0

    /**
     * Adds the blocks of [parent] to [destination]; blank lines after the last of them wait there for what follows.
     * Loose text becomes blocks of [textKind], by default paragraphs, or notes inside one.
     */
    fun collectChildren(
        parent: Element,
        inheritedStyle: BookDocumentStyle,
        noteContext: Boolean,
        destination: HtmlProseBlockFlow,
        inheritedFragments: List<String> = emptyList(),
        excludedChildren: Set<Element> = emptySet(),
        textKind: BookDocumentBlockKind? = null,
    ) {
        // The parent's margins belong to its box, not to the blocks of its loose text.
        val style = inheritedStyle.resolvedFor(parent).withoutSpacing()
        val isNote = noteContext || parent.attr("role") in setOf("doc-endnote", "doc-endnotes", "note")
        val textRole = BookDocumentBlockRole(textKind ?: paragraphKind(isNote))
        val fragments = HtmlProsePendingFragments(parent.fragments() + inheritedFragments)
        val initialSize = destination.size
        val run = mutableListOf<Node>()
        fun flushRun() {
            if (run.isEmpty()) return
            val start = destination.size
            addTextAndPictures(run.toList(), parent, textRole, style, fragments, destination)
            destination.spaceAbove(start)
            run.clear()
        }

        val children = parent.childNodes()
        val paragraphBreaks = HtmlProseParagraphBreaks.of(children)
        children.forEach { node ->
            if (node in excludedChildren) return@forEach
            if (paragraphBreaks.startsBreak(node)) {
                flushRun()
                destination.addBlankLines(paragraphBreaks.blankLinesAt(node), style)
            }
            when {
                paragraphBreaks.inBreak(node) -> fragments.add(node)
                node is Element && node.isBlockElement() -> {
                    flushRun()
                    if (addBlockElement(node, style, isNote, fragments.waiting, destination)) {
                        fragments.taken()
                    } else {
                        fragments.add(node)
                    }
                }
                else -> run.add(node)
            }
        }
        flushRun()
        fragments.leadToEndOf(destination, initialSize)
    }

    @IgnorableReturnValue
    private fun addBlockElement(
        element: Element,
        inheritedStyle: BookDocumentStyle,
        noteContext: Boolean,
        inheritedFragments: List<String>,
        destination: HtmlProseBlockFlow,
    ): Boolean {
        val layout = element.contentLayout()
        val elementStyle = inheritedStyle.resolvedFor(element)
        val box = element.documentBoxStyle(elementStyle, container = layout != ContentLayout.OWN)
        val style = if (box?.framed == true) elementStyle.withoutSpacing() else elementStyle
        val start = destination.size
        val blankSpaceAbove = if (box != null) destination.takeBlankSpace() else null
        val added = addContent(element, layout, box, style, noteContext, inheritedFragments, destination)
        if (added) {
            // Stacked children have already taken the blank lines above them.
            if (layout != ContentLayout.STACKED) destination.spaceAbove(start)
            if (box != null) destination.spaceBelowLast()
            if (element.normalName() == "li") destination.mark(start, element)
        } else {
            destination.addEmptyElement(element, layout, elementStyle)
        }
        val floats = destination.applyFloat(start, element)
        // A float's width and side margins size its slot beside the text, so its box keeps only what it draws.
        val enclosing = if (floats) box?.insideFloat() else box
        if (enclosing != null) destination.enclose(start, HtmlProseParsedBox(enclosing))
        if (blankSpaceAbove != null) destination.restoreAbove(start, blankSpaceAbove)
        return added
    }

    /** Adds [element] as the content of one item of a side-by-side row. */
    internal fun addItemElement(
        element: Element,
        inheritedStyle: BookDocumentStyle,
        noteContext: Boolean,
        destination: HtmlProseBlockFlow,
    ) = nested {
        addBlockElement(element, inheritedStyle, noteContext, emptyList(), destination)
        destination.spaceBelowLast()
    }

    private fun addContent(
        element: Element,
        layout: ContentLayout,
        box: BookDocumentBoxStyle?,
        style: BookDocumentStyle,
        noteContext: Boolean,
        inheritedFragments: List<String>,
        destination: HtmlProseBlockFlow,
    ): Boolean = when (layout) {
        ContentLayout.STACKED -> addStackedChildren(element, style, noteContext, inheritedFragments, destination)
        ContentLayout.SIDE_BY_SIDE -> if (element.normalName() == "table") {
            addTableGrid(element, style, noteContext, inheritedFragments, destination)
        } else {
            val sideBySide = checkNotNull(element.sideBySideLayout())
            addSideBySideBlock(element, sideBySide, style, noteContext, inheritedFragments, destination)
        }
        ContentLayout.OWN -> addOwnContent(element, box, style, noteContext, inheritedFragments, destination)
    }

    private fun addOwnContent(
        element: Element,
        box: BookDocumentBoxStyle?,
        style: BookDocumentStyle,
        noteContext: Boolean,
        inheritedFragments: List<String>,
        destination: HtmlProseBlockFlow,
    ): Boolean = when (element.normalName()) {
        "h1", "h2", "h3", "h4", "h5", "h6" -> {
            val level = element.normalName().drop(1).toInt()
            val role = BookDocumentBlockRole(BookDocumentBlockKind.HEADING, level = level)
            addTextElement(element, role, style, inheritedFragments, destination)
        }
        "figcaption", "caption" -> {
            val role = BookDocumentBlockRole(BookDocumentBlockKind.CAPTION)
            addTextElement(element, role, style, inheritedFragments, destination)
        }
        "pre" -> {
            val role = BookDocumentBlockRole(BookDocumentBlockKind.PREFORMATTED)
            addTextBlock(
                element.childNodes(),
                element,
                role,
                style,
                inheritedFragments,
                destination,
                preserveWhitespace = true,
            )
        }
        "table" -> addTableBlock(element, box, style, inheritedFragments, destination) ||
            addStackedChildren(element, style, noteContext, inheritedFragments, destination)
        "figure" -> addFigureBlock(element, style, inheritedFragments, destination)
        "details" -> addDisclosureBlock(element, style, noteContext, inheritedFragments, destination)
        "hr" -> addThematicBreak(element, box?.decorated == true, style, inheritedFragments, destination)
        else -> {
            val unsupported = element.attr("data-katari-unsupported").takeIf(String::isNotBlank)
            if (unsupported != null) {
                addUnsupportedBlock(unsupported, element, style, inheritedFragments, destination)
            } else {
                val role = BookDocumentBlockRole(paragraphKind(noteContext))
                addTextElement(element, role, style, inheritedFragments, destination)
            }
        }
    }

    private fun addStackedChildren(
        element: Element,
        style: BookDocumentStyle,
        noteContext: Boolean,
        inheritedFragments: List<String>,
        destination: HtmlProseBlockFlow,
    ): Boolean {
        val start = destination.size
        val textKind = when (element.normalName()) {
            "figcaption", "caption" -> BookDocumentBlockKind.CAPTION
            else -> null
        }
        collectChildren(element, style, noteContext, destination, inheritedFragments, textKind = textKind)
        if (element.normalName() == "p") {
            // The lines of a verse, which the reader's own paragraph settings would pull apart
            destination.changeRoles(start) { role ->
                if (role.kind ==
                    BookDocumentBlockKind.PARAGRAPH
                ) {
                    role.copy(kind = BookDocumentBlockKind.OTHER)
                } else {
                    role
                }
            }
        }
        return destination.size > start
    }

    private fun paragraphKind(noteContext: Boolean) =
        if (noteContext) BookDocumentBlockKind.NOTE else BookDocumentBlockKind.PARAGRAPH

    /** How [this] block element lays its content out, which decides whose its margins are. */
    private fun Element.contentLayout(): ContentLayout = when (normalName()) {
        in TEXT_ELEMENTS -> stackedIf(children().any(Element::isBlockElement))
        in OWN_LAYOUT_ELEMENTS -> ContentLayout.OWN
        "figure" -> stackedIf(!isPictureWithCaption())
        "details" -> stackedIf(!nestsFurther)
        "table" -> when {
            isDataTable() -> ContentLayout.OWN
            nestsFurther && tableColumns() in 2..MAX_GRID_COLUMNS -> ContentLayout.SIDE_BY_SIDE
            else -> ContentLayout.STACKED
        }
        else -> when {
            hasAttr("data-katari-unsupported") -> ContentLayout.OWN
            nestsFurther && sideBySideLayout() != null -> ContentLayout.SIDE_BY_SIDE
            else -> ContentLayout.STACKED
        }
    }

    private fun stackedIf(condition: Boolean) = if (condition) ContentLayout.STACKED else ContentLayout.OWN

    private fun MutableList<HtmlProseParsedBlock>.mark(start: Int, item: Element) {
        val list = item.parent()?.takeIf { it.normalName() == "ol" || it.normalName() == "ul" } ?: return
        if (item !in listOrdinals) listOrdinals += list.listOrdinals()
        val marker = item.listMarker(listOrdinals.getValue(item)) ?: return
        val first = this[start]
        // Of an item that starts with a list of its own, the inner marker is the one beside the text
        if (first.style.flow.listMarker != null) return
        this[start] = first.copy(style = first.style.copy(flow = first.style.flow.copy(listMarker = marker)))
    }

    private fun HtmlProseBlockFlow.addEmptyElement(element: Element, layout: ContentLayout, style: BookDocumentStyle) {
        val lines = element.blankLines()
        if (lines > 0) {
            if (layout != ContentLayout.STACKED) addBlankLines(lines, style)
        } else {
            // Pages use empty elements of a set height as gaps
            parseCssLength(element.documentStyle("height"))?.toEm()?.let { addBlankSpace(it, style) }
        }
    }

    internal fun parseInline(
        nodes: List<Node>,
        element: Element,
        style: BookDocumentStyle,
        preserveWhitespace: Boolean = false,
        keepsBlankLines: Boolean = true,
    ) = HtmlProseInlineParser(element, style, preserveWhitespace, keepsBlankLines).parse(nodes)

    internal fun claimSemanticUnit() = context.claimSemanticUnit()

    internal fun claimCanonicalText(length: Int) = context.claimCanonicalText(length)

    internal fun collectNested(
        parent: Element,
        style: BookDocumentStyle,
        noteContext: Boolean,
        excludedChildren: Set<Element> = emptySet(),
    ): List<HtmlProseParsedBlock> = nested {
        HtmlProseBlockFlow().also { flow ->
            collectChildren(parent, style, noteContext, flow, excludedChildren = excludedChildren)
            flow.spaceBelowLast()
        }
    }

    // Each level of contents inside contents holds the text of all the levels in it again
    private val nestsFurther: Boolean
        get() = nestedContents < HtmlProseChapterContract.MAX_NESTED_CONTENTS

    private inline fun <T> nested(collect: () -> T): T {
        nestedContents++
        return collect().also { nestedContents-- }
    }
}

private enum class ContentLayout {
    /** The children stack in the flow around the element. */
    STACKED,

    /** The children are items next to each other. */
    SIDE_BY_SIDE,

    /** The element makes blocks of its own from what is in it. */
    OWN,
}

internal fun Element.isBlockElement(): Boolean = normalName() in BLOCK_ELEMENTS

private val BLOCK_ELEMENTS = setOf(
    "address", "article", "aside", "blockquote", "caption", "dd", "details", "div", "dl", "dt",
    "figcaption", "figure", "footer", "h1", "h2", "h3", "h4", "h5", "h6", "header", "hr",
    "li", "main", "nav", "ol", "p", "pre", "section", "table", "tbody", "td", "tfoot", "th",
    "thead", "tr", "ul",
)

// Elements that are one paragraph unless there are blocks in them
private val TEXT_ELEMENTS = setOf("p", "address", "dt", "dd", "figcaption", "caption", "li")
private val OWN_LAYOUT_ELEMENTS = setOf("h1", "h2", "h3", "h4", "h5", "h6", "pre", "hr")
private const val MAX_GRID_COLUMNS = 24

/**
 * Marks a single block added since [start] as floating when its element floats, and returns whether it does; a
 * float made of several blocks stays in normal flow. A block of an element that clears floats starts below them.
 */
private fun MutableList<HtmlProseParsedBlock>.applyFloat(start: Int, element: Element): Boolean {
    if (start == size) return false
    val float = element.documentFloat()?.takeIf { size - start == 1 }
    if (float != null) {
        val block = this[start]
        this[start] = block.copy(style = block.style.copy(flow = block.style.flow.copy(float = float)))
    }
    if (element.clearsFloats()) {
        val block = this[start]
        this[start] = block.copy(style = block.style.copy(flow = block.style.flow.copy(clearsFloats = true)))
    }
    return float != null
}
