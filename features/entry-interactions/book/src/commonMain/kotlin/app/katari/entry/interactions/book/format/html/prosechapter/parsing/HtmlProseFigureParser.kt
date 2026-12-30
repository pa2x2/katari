package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocumentAlignment
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentFloat
import app.katari.entry.interactions.book.document.model.BookDocumentImage
import app.katari.entry.interactions.book.document.model.BookDocumentInsets
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentBoxStyle
import app.katari.entry.interactions.book.format.html.prosechapter.style.documentFloat
import app.katari.entry.interactions.book.format.html.prosechapter.style.framed
import app.katari.entry.interactions.book.format.html.prosechapter.style.imagePosition
import app.katari.entry.interactions.book.format.html.prosechapter.style.imageSize
import app.katari.entry.interactions.book.format.html.prosechapter.style.insideFloat
import app.katari.entry.interactions.book.format.html.prosechapter.style.resolvedFor
import app.katari.entry.interactions.book.format.html.prosechapter.style.withoutPlacement
import org.jsoup.nodes.Element

/** Whether [this] figure is one picture with a caption, which are drawn as one block. */
internal fun Element.isPictureWithCaption(): Boolean {
    val caption = select("figcaption").singleOrNull() ?: return false
    val picture = select("img").singleOrNull() ?: return false
    if (picture.parents().contains(caption) || select("table, ol, ul, pre, hr, details").isNotEmpty()) return false
    return caption.text().isNotBlank() && text().trim() == caption.text().trim()
}

/** Adds a figure that [isPictureWithCaption]. */
internal fun HtmlProseBlockParser.addFigureBlock(
    element: Element,
    style: BookDocumentStyle,
    inheritedFragments: List<String>,
    destination: MutableList<HtmlProseParsedBlock>,
): Boolean {
    val picture = checkNotNull(element.selectFirst("img"))
    val captionStyle = style.resolvedFor(checkNotNull(element.selectFirst("figcaption")))
    addPictureBlock(
        picture = picture,
        figure = element,
        // An image floated inside a figure floats with its caption
        float = picture.documentFloat(),
        style = style.copy(alignment = picture.imagePosition() ?: captionStyle.alignment),
        inheritedFragments = inheritedFragments,
        destination = destination,
    )
    return true
}

/**
 * Adds a picture as a block of its own, inside the border and margins the book gives it. One [alongText] of the same
 * element starts where that text does, and any other whose place the book leaves open is centred.
 */
internal fun HtmlProseBlockParser.addPicture(
    picture: Element,
    alongText: Boolean,
    style: BookDocumentStyle,
    inheritedFragments: List<String>,
    destination: MutableList<HtmlProseParsedBlock>,
) {
    val start = destination.size
    val float = picture.documentFloat()
    addPictureBlock(
        picture = picture,
        figure = null,
        float = float,
        style = style.copy(
            alignment = picture.imagePosition()
                ?: style.alignment.takeUnless { alongText && it == BookDocumentAlignment.JUSTIFY }
                ?: BookDocumentAlignment.START.takeIf { alongText },
        ),
        inheritedFragments = inheritedFragments,
        destination = destination,
    )
    // The picture has the width and place in its row that its element declares, not the box around it
    val box = picture.documentBoxStyle(style, container = true)?.withoutPlacement() ?: return
    if (box.framed || box.marginEm != BookDocumentInsets()) {
        destination.enclose(start, HtmlProseParsedBox(if (float != null) box.insideFloat() ?: return else box))
    }
}

private fun HtmlProseBlockParser.addPictureBlock(
    picture: Element,
    figure: Element?,
    float: BookDocumentFloat?,
    style: BookDocumentStyle,
    inheritedFragments: List<String>,
    destination: MutableList<HtmlProseParsedBlock>,
) {
    val resourceId = picture.attr("src").trim()
    require(resourceId.isNotEmpty()) { "HTML image does not reference a readable publication resource" }
    val alt = picture.attr("alt").trim().takeIf(String::isNotEmpty)?.let { text ->
        HtmlProseInlineFragment(text, emptyList(), emptyList(), emptyMap())
    }
    val decorative = picture.hasAttr("alt") && picture.attr("alt").isBlank()
    val captionElement = figure?.selectFirst("figcaption")
    val caption = captionElement?.let { parseInline(listOf(it), figure, style) }

    claimSemanticUnit()
    val canonical = StringBuilder()
    val altRich = alt?.let { value ->
        canonical.append(value.text)
        value.toRichText()
    }
    if (canonical.isEmpty()) canonical.append('\uFFFC')
    val captionRich = caption?.let { value ->
        canonical.append('\n')
        val start = canonical.length
        canonical.append(value.text)
        value.toRichText(start)
    }
    canonical.append("\n\n")
    claimCanonicalText(canonical.length)
    val fragments = linkedSetOf<String>().apply {
        addAll(inheritedFragments)
        addAll(figure?.fragments().orEmpty())
        addAll(picture.fragments())
        addAll(captionElement?.fragments().orEmpty())
        addAll(caption?.anchors?.keys.orEmpty())
    }
    val captionStart = if (captionRich == null) 0 else captionRich.range.start
    val anchors = linkedMapOf<String, Int>().apply {
        fragments.forEach { putIfAbsent(it, 0) }
        caption?.anchors?.forEach { (fragment, offset) -> put(fragment, captionStart + offset) }
    }
    destination += HtmlProseParsedBlock(
        text = canonical.toString(),
        plainText = listOfNotNull(alt?.text, caption?.text).joinToString("\n").trim(),
        role = BookDocumentBlockRole(BookDocumentBlockKind.FIGURE),
        content = BookDocumentBlockContent.Figure(
            image = BookDocumentImage(
                resourceId = resourceId,
                alternativeText = altRich,
                size = picture.imageSize(floats = float != null),
                decorative = decorative,
            ),
            caption = captionRich,
        ),
        // An image floated inside a paragraph floats on its own, beside the text after it.
        style = style.copy(flow = style.flow.copy(float = float)),
        explicitId = figure?.fragments()?.firstOrNull() ?: picture.fragments().firstOrNull()
            ?: inheritedFragments.firstOrNull(),
        fragments = fragments.toList(),
        anchors = anchors,
    )
}
