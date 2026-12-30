package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

internal fun HtmlProseBlockParser.addTextBlock(
    nodes: List<Node>,
    element: Element,
    role: BookDocumentBlockRole,
    style: BookDocumentStyle,
    inheritedFragments: List<String>,
    destination: MutableList<HtmlProseParsedBlock>,
    preserveWhitespace: Boolean = false,
): Boolean {
    val keepsBlankLines = role.kind != BookDocumentBlockKind.HEADING
    val rendered = parseInline(nodes, element, style, preserveWhitespace, keepsBlankLines)
    if (rendered.text.isBlank()) return false
    val canonical = rendered.withParagraphTerminator()
    claimSemanticUnit()
    claimCanonicalText(canonical.text.length)
    val fragments = (inheritedFragments + element.fragments() + canonical.anchors.keys).distinct()
    destination += HtmlProseParsedBlock(
        text = canonical.text,
        plainText = rendered.text.trim(),
        role = role,
        content = BookDocumentBlockContent.Text(canonical.toRichText(), preserveWhitespace),
        style = style,
        explicitId = element.fragments().firstOrNull() ?: inheritedFragments.firstOrNull(),
        fragments = fragments,
        anchors = canonical.anchors,
    )
    return true
}

internal fun HtmlProseBlockParser.addThematicBreak(
    element: Element,
    drawnByBox: Boolean,
    style: BookDocumentStyle,
    inheritedFragments: List<String>,
    destination: MutableList<HtmlProseParsedBlock>,
): Boolean {
    claimSemanticUnit()
    claimCanonicalText(3)
    val fragments = (inheritedFragments + element.fragments()).distinct()
    destination += HtmlProseParsedBlock(
        text = "\uFFFC\n\n",
        plainText = "",
        role = BookDocumentBlockRole(BookDocumentBlockKind.THEMATIC_BREAK),
        content = BookDocumentBlockContent.ThematicBreak(drawnByBox),
        style = style,
        explicitId = fragments.firstOrNull(),
        fragments = fragments,
        anchors = fragments.associateWith { 0 },
    )
    return true
}

internal fun HtmlProseBlockParser.addUnsupportedBlock(
    type: String,
    element: Element,
    style: BookDocumentStyle,
    inheritedFragments: List<String>,
    destination: MutableList<HtmlProseParsedBlock>,
): Boolean {
    claimSemanticUnit()
    val fragments = (inheritedFragments + element.fragments()).distinct()
    val plain = "Unsupported ${type.take(64)} content"
    claimCanonicalText(plain.length + 2)
    destination += HtmlProseParsedBlock(
        text = "$plain\n\n",
        plainText = plain,
        role = BookDocumentBlockRole(BookDocumentBlockKind.UNSUPPORTED),
        content = BookDocumentBlockContent.Unsupported(type.take(64)),
        style = style,
        explicitId = fragments.firstOrNull(),
        fragments = fragments,
        anchors = fragments.associateWith { 0 },
    )
    return true
}
