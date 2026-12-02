package app.katari.entry.interactions.book.document.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyle
import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyleRange
import app.katari.entry.interactions.book.document.model.BookDocumentLink
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.reader.links.BOOK_DOCUMENT_LINK_TAG_PREFIX
import app.katari.entry.interactions.book.document.reader.search.BookDocumentSearchMark
import app.katari.presentation.kit.content.documentSpanStyle

internal fun BookDocumentTextPresentation.toSelectableAnnotatedString(
    fonts: Map<String, FontFamily>,
    links: List<BookDocumentLink>,
    inlineStyles: List<BookDocumentInlineStyleRange>,
    token: String,
    baseFontSize: Float,
    linkColor: Color,
    onLinkClick: (BookDocumentLinkTarget) -> Unit,
    authored: BookDocumentAuthoredText? = null,
    searchMarks: List<BookDocumentSearchMark> = emptyList(),
    searchMatchColor: Color = Color.Unspecified,
    currentSearchMatchColor: Color = Color.Unspecified,
    verticalText: Boolean = false,
): AnnotatedString = AnnotatedString.Builder(text).apply {
    if (length > 0) {
        addStringAnnotation(BOOK_DOCUMENT_SELECTION_TOKEN_TAG, token, 0, length)
    }
    inlineStyles.forEach { range ->
        val start = this@toSelectableAnnotatedString.start(range.start)
        val end = this@toSelectableAnnotatedString.end(range.endExclusive)
        if (end <= start) return@forEach
        val style = range.style
        // Readings and emphasis marks are drawn over the text, not styled into it
        if (style != BookDocumentInlineStyle(reading = style.reading, emphasisMark = style.emphasisMark)) {
            addStyle(style.toComposeSpanStyle(baseFontSize, fonts, authored), start, end)
        }
    }
    links.forEachIndexed { index, link ->
        val start = this@toSelectableAnnotatedString.start(link.start)
        val end = this@toSelectableAnnotatedString.end(link.endExclusive)
        if (end <= start) return@forEachIndexed
        val linkStyle = documentSpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
        // Compose lays a link's own styles over every other, which would show the characters vertical text blanks
        if (verticalText) addStyle(linkStyle, start, end)
        addLink(
            LinkAnnotation.Clickable(
                tag = "$BOOK_DOCUMENT_LINK_TAG_PREFIX$index",
                styles = if (verticalText) null else TextLinkStyles(style = linkStyle),
                linkInteractionListener = LinkInteractionListener { onLinkClick(link.target) },
            ),
            start,
            end,
        )
    }
    // After the book's own styles, so a mark shows over a background the book gives its text.
    searchMarks.forEach { mark ->
        val start = this@toSelectableAnnotatedString.start(mark.start)
        val end = this@toSelectableAnnotatedString.end(mark.endExclusive)
        if (end <= start) return@forEach
        val color = if (mark.current) currentSearchMatchColor else searchMatchColor
        addStyle(documentSpanStyle(background = color), start, end)
    }
}.toAnnotatedString()

private fun BookDocumentInlineStyle.toComposeSpanStyle(
    baseFontSize: Float,
    fonts: Map<String, FontFamily>,
    authored: BookDocumentAuthoredText?,
): SpanStyle {
    val background = authored?.styling?.surface(backgroundArgb) ?: Color.Unspecified
    val surface = background.takeOrElse { authored?.backdrop ?: Color.Unspecified }
    val color = when {
        authored == null -> Color.Unspecified
        foregroundArgb != null -> authored.styling.text(foregroundArgb, surface)
        background.isSpecified -> authored.styling.inheritedText(authored.textColor, background)
        else -> Color.Unspecified
    }
    val decorations = buildList {
        if (underline) add(TextDecoration.Underline)
        if (strikethrough) add(TextDecoration.LineThrough)
    }
    val scale = fontSizeScale ?: if (small) SMALL_TEXT_SCALE else 1f
    return documentSpanStyle(
        color = color,
        background = background,
        letterSpacing = letterSpacingEm?.em ?: TextUnit.Unspecified,
        smallCaps = smallCaps,
        shadow = authored?.textShadow(textShadow, color.takeOrElse { authored.textColor }, surface),
        fontSize = (baseFontSize * scale).sp,
        bold = bold,
        italic = italic,
        fontFamily = fontFamily.toComposeFontFamily(fonts).takeUnless { it == FontFamily.Default }
            ?: if (code) FontFamily.Monospace else null,
        textDecoration = decorations.takeIf(List<TextDecoration>::isNotEmpty)
            ?.let(TextDecoration::combine),
        baselineShift = when {
            subscript -> BaselineShift.Subscript
            superscript -> BaselineShift.Superscript
            else -> null
        },
        localeList = languageTag?.let { language -> LocaleList(Locale(language)) },
    )
}

private const val SMALL_TEXT_SCALE = 0.8f
