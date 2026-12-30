package app.katari.entry.interactions.book.format.html.prosechapter.style

import app.katari.entry.interactions.book.document.model.BookDocumentAlignment
import app.katari.entry.interactions.book.document.model.BookDocumentFlowStyle
import app.katari.entry.interactions.book.document.model.BookDocumentFontFamily
import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyle
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.document.model.BookDocumentTextContext
import app.katari.entry.interactions.book.document.model.BookDocumentTextDirection
import app.katari.entry.interactions.book.document.model.BookDocumentTextTransform
import app.katari.entry.interactions.book.document.model.DEFAULT_LINE_HEIGHT_SCALE
import app.katari.entry.interactions.book.document.model.MAX_FONT_SCALE
import app.katari.entry.interactions.book.document.model.MAX_SPACING_EM
import app.katari.entry.interactions.book.document.model.MIN_FONT_SCALE
import app.katari.entry.interactions.book.format.declaredWritingMode
import app.katari.entry.interactions.book.format.html.prosechapter.css.DOCUMENT_STYLE_ATTRIBUTE_PREFIX
import app.katari.entry.interactions.book.format.html.prosechapter.css.isTransparentColor
import app.katari.entry.interactions.book.format.html.prosechapter.css.parseCssColor
import app.katari.entry.interactions.book.format.html.prosechapter.css.parseCssLength
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.fontFamilyCandidates
import app.katari.entry.interactions.book.publication.BookWritingMode
import org.jsoup.nodes.Element

/**
 * Resolves the block style of [element] inside a parent styled `this`: inherited CSS properties fall back to the
 * parent's value when the element doesn't declare them, margins don't inherit.
 */
internal fun BookDocumentStyle.resolvedFor(element: Element): BookDocumentStyle {
    val properties = element.documentStyleProperties()
    val fontSize = properties.fontSizeEm()?.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE) ?: fontSizeScale
    // Lengths inherit as they are, so in text of another size they are another share of it
    val inherited = fontSizeScale / fontSize
    return BookDocumentStyle(
        alignment = properties["text-align"].toAlignment() ?: alignment,
        foregroundArgb = properties["color"].toArgb() ?: foregroundArgb,
        fontFamily = properties.toFontFamily() ?: fontFamily,
        fontSizeScale = fontSize,
        bold = properties["font-weight"].toBold() ?: bold,
        italic = properties["font-style"].toItalic() ?: italic,
        letterSpacingEm = properties["letter-spacing"].toTextSpacingEm(fontSize)
            ?: (letterSpacingEm * inherited).coerceIn(TEXT_SPACING_EM),
        wordSpacingEm = properties["word-spacing"].toTextSpacingEm(fontSize)
            ?: (wordSpacingEm * inherited).coerceIn(TEXT_SPACING_EM),
        textTransform = properties["text-transform"].toTextTransform(textTransform),
        smallCaps = properties["font-variant"].toSmallCaps() ?: smallCaps,
        textShadow = properties["text-shadow"]?.toTextShadow() ?: textShadow.takeIf { "text-shadow" !in properties },
        flow = BookDocumentFlowStyle(
            spacingBeforeEm = properties["margin-top"].toSpacingEm(),
            spacingAfterEm = properties["margin-bottom"].toSpacingEm(),
            lineHeightScale = properties["line-height"].toLineHeightScale() ?: lineHeightScale,
            firstLineIndentEm = (
                parseCssLength(properties["text-indent"])?.toEm()?.div(fontSize) ?: (firstLineIndentEm * inherited)
                ).coerceIn(-8f, 8f),
            direction = (properties["direction"] ?: element.attr("dir")).toTextDirection() ?: direction,
            languageTag = element.declaredLanguageTag() ?: languageTag,
        ),
    )
}

/** The style without the spacing around the block, for blocks whose element's margins belong to a box. */
internal fun BookDocumentStyle.withoutSpacing(): BookDocumentStyle =
    copy(flow = flow.copy(spacingBeforeEm = 0f, spacingAfterEm = 0f))

/**
 * What [this] element, inside a block whose text is [blockFontSizeEm] large, changes about the text in it, or null when
 * it changes nothing. [fontSizeEm] is the element's own text size and [decorations] every line drawn through its text,
 * those of the elements around it included, since a text layout draws only the innermost span's.
 */
internal fun Element.documentInlineStyle(
    blockFontSizeEm: Float,
    fontSizeEm: Float,
    decorations: Set<BookDocumentTextDecoration>,
): BookDocumentInlineStyle? {
    val properties = documentStyleProperties()
    // Pages reset `vertical-align` to raise a note reference with `position` instead
    val vertical = when (properties["vertical-align"]?.trim()?.lowercase()) {
        "sub" -> "sub"
        "super" -> "super"
        else -> when (normalName()) {
            "sub" -> "sub"
            "sup" -> "super"
            else -> null
        }
    }
    val ownDecorations = if (textDecorations().isEmpty()) emptySet() else decorations
    return BookDocumentInlineStyle(
        foregroundArgb = properties["color"].toArgb(),
        backgroundArgb = properties["background-color"].toArgb()?.takeUnless(Long::isTransparentColor),
        fontFamily = properties.toFontFamily(),
        fontSizeScale = properties.fontSizeEm()?.let { fontSizeEm / blockFontSizeEm }?.coerceIn(INLINE_FONT_SCALE),
        bold = properties["font-weight"].toBold(),
        italic = properties["font-style"].toItalic(),
        underline = BookDocumentTextDecoration.UNDERLINE in ownDecorations,
        strikethrough = BookDocumentTextDecoration.STRIKETHROUGH in ownDecorations,
        subscript = vertical == "sub",
        superscript = vertical == "super",
        letterSpacingEm = properties["letter-spacing"].toTextSpacingEm(fontSizeEm),
        textTransform = properties["text-transform"].toTextTransform(null),
        smallCaps = properties["font-variant"].toSmallCaps() == true,
        textShadow = properties["text-shadow"].toTextShadow(),
        emphasisMark = properties["text-emphasis-style"].toEmphasisMark(),
        textContext = BookDocumentTextContext(declaredLanguageTag(), attr("dir").toTextDirection()),
    ).takeIf(BookDocumentInlineStyle::hasEffect)
}

/** The text size [this] element declares, in em of the base text size, within what the document model allows. */
internal fun Element.declaredFontSizeEm(): Float? = documentStyleProperties().fontSizeEm()

internal enum class BookDocumentTextDecoration { UNDERLINE, STRIKETHROUGH }

/** The lines [this] element draws through its text and that of the elements in it. */
internal fun Element.textDecorations(): Set<BookDocumentTextDecoration> {
    val lines = attr("${DOCUMENT_STYLE_ATTRIBUTE_PREFIX}text-decoration-line").lowercase().split(' ')
    return buildSet {
        if ("underline" in lines) add(BookDocumentTextDecoration.UNDERLINE)
        if ("line-through" in lines) add(BookDocumentTextDecoration.STRIKETHROUGH)
    }
}

/**
 * The mark a `text-emphasis-style` puts over each character: a quoted string's first character, or a shape filled or
 * open. A fill alone takes the circle horizontal text defaults to, and a shape alone is filled.
 */
private fun String?.toEmphasisMark(): String? {
    val value = this?.trim() ?: return null
    if (value.startsWith('"') || value.startsWith('\'')) {
        return value.trim('"', '\'').takeIf(String::isNotBlank)?.let { it.substring(0, it.offsetByCodePoints(0, 1)) }
    }
    val keywords = value.lowercase().split(' ').filter(String::isNotEmpty)
    if (keywords.isEmpty() || "none" in keywords) return null
    val open = "open" in keywords
    return when (keywords.firstOrNull { it != "filled" && it != "open" } ?: "circle") {
        "dot" -> if (open) "\u25E6" else "\u2022"
        "circle" -> if (open) "\u25CB" else "\u25CF"
        "double-circle" -> if (open) "\u25CE" else "\u25C9"
        "triangle" -> if (open) "\u25B3" else "\u25B2"
        "sesame" -> if (open) "\uFE46" else "\uFE45"
        else -> null
    }
}

internal fun Element.documentStyleProperties(): Map<String, String> = buildMap {
    attributes().asList().forEach { attribute ->
        if (attribute.key.startsWith(DOCUMENT_STYLE_ATTRIBUTE_PREFIX)) {
            put(attribute.key.removePrefix(DOCUMENT_STYLE_ATTRIBUTE_PREFIX), attribute.value)
        }
    }
}

/** The value [this] element has for [property], in lowercase; empty when it declares none. */
internal fun Element.documentStyle(property: String): String =
    attr("$DOCUMENT_STYLE_ATTRIBUTE_PREFIX$property").trim().lowercase()

/** How [this] element's `writing-mode` sets its text; null where it declares none or a mode Katari doesn't set. */
internal fun Element.declaredWritingMode(): BookWritingMode? =
    declaredWritingMode(attr("${DOCUMENT_STYLE_ATTRIBUTE_PREFIX}writing-mode"))

private fun String?.toAlignment(): BookDocumentAlignment? = when (this?.trim()?.lowercase()) {
    "left", "start" -> BookDocumentAlignment.START
    "center" -> BookDocumentAlignment.CENTER
    "right", "end" -> BookDocumentAlignment.END
    "justify" -> BookDocumentAlignment.JUSTIFY
    else -> null
}

private fun String?.toTextDirection(): BookDocumentTextDirection? = when (this?.trim()?.lowercase()) {
    "ltr" -> BookDocumentTextDirection.LEFT_TO_RIGHT
    "rtl" -> BookDocumentTextDirection.RIGHT_TO_LEFT
    else -> null
}

private fun Element.declaredLanguageTag(): String? = attr("lang")
    .ifBlank { attr("xml:lang") }
    .trim()
    .take(64)
    .takeIf(String::isNotEmpty)

private fun String?.toLineHeightScale(): Float? {
    if (this == null) return null
    return if (trim().equals(
            "normal",
            ignoreCase = true,
        )
    ) {
        DEFAULT_LINE_HEIGHT_SCALE
    } else {
        toFloatOrNull()?.coerceIn(0.8f, 3f)
    }
}

private fun String?.toGenericFontFamily(): BookDocumentFontFamily.Generic? =
    this?.fontFamilyCandidates()?.firstNotNullOfOrNull(GENERIC_FONT_FAMILIES::get)?.let(BookDocumentFontFamily::Generic)

private fun Map<String, String>.toFontFamily(): BookDocumentFontFamily? =
    get("font-resource")?.trim()?.takeIf(String::isNotEmpty)?.let(BookDocumentFontFamily::Resource)
        ?: get("font-family").toGenericFontFamily()

private fun String?.toBold(): Boolean? {
    val value = this?.trim()?.lowercase() ?: return null
    return when {
        value in setOf("bold", "bolder") -> true
        value in setOf("normal", "lighter") -> false
        else -> value.toIntOrNull()?.let { it >= 600 }
    }
}

private fun String?.toItalic(): Boolean? = when (this?.trim()?.lowercase()?.substringBefore(' ')) {
    "italic", "oblique" -> true
    "normal" -> false
    else -> null
}

private fun String?.toSmallCaps(): Boolean? = when (this?.trim()?.lowercase()) {
    null -> null
    "small-caps", "all-small-caps", "petite-caps", "all-petite-caps" -> true
    else -> false
}

// "none" ends an inherited transform; an unknown value keeps it.
private fun String?.toTextTransform(inherited: BookDocumentTextTransform?): BookDocumentTextTransform? =
    when (this?.trim()?.lowercase()) {
        "uppercase" -> BookDocumentTextTransform.UPPERCASE
        "lowercase" -> BookDocumentTextTransform.LOWERCASE
        "capitalize" -> BookDocumentTextTransform.CAPITALIZE
        "none" -> null
        else -> inherited
    }

/** Letter or word spacing in em of text [fontSizeEm] large, within what the document model allows. */
private fun String?.toTextSpacingEm(fontSizeEm: Float): Float? {
    if (this?.trim().equals("normal", ignoreCase = true)) return 0f
    return parseCssLength(this)?.toEm()?.div(fontSizeEm)?.coerceIn(TEXT_SPACING_EM)
}

private fun String?.toSpacingEm(): Float = parseCssLength(this)?.toEm()?.coerceIn(0f, MAX_SPACING_EM) ?: 0f

private fun Map<String, String>.fontSizeEm(): Float? =
    parseCssLength(get("font-size"))?.toEm()?.takeIf { it > 0f }

private fun String?.toArgb(): Long? = parseCssColor(this)

private val TEXT_SPACING_EM = -0.5f..2f
private val INLINE_FONT_SCALE = MIN_FONT_SCALE / MAX_FONT_SCALE..MAX_FONT_SCALE / MIN_FONT_SCALE

// Books name faces the reader may not have, which then stand for the kind of face they are
private val GENERIC_FONT_FAMILIES: Map<String, BookDocumentFontFamily.GenericFamily> = buildMap {
    listOf(
        "serif", "ui-serif", "georgia", "times", "times new roman", "garamond", "eb garamond", "adobe garamond pro",
        "palatino", "palatino linotype", "book antiqua", "baskerville", "cambria", "constantia", "didot",
        "hoefler text", "bookerly", "charter", "bodoni mt", "century schoolbook", "minion pro", "merriweather",
        "lora", "crimson text", "noto serif", "source serif pro", "playfair display", "pt serif",
    ).forEach { put(it, BookDocumentFontFamily.GenericFamily.SERIF) }
    listOf(
        "sans-serif", "system-ui", "ui-sans-serif", "-apple-system", "blinkmacsystemfont", "arial", "helvetica",
        "helvetica neue", "verdana", "tahoma", "trebuchet ms", "segoe ui", "roboto", "calibri", "candara",
        "gill sans", "futura", "optima", "open sans", "lato", "inter", "noto sans", "montserrat", "nunito",
        "source sans pro", "pt sans", "ubuntu",
    ).forEach { put(it, BookDocumentFontFamily.GenericFamily.SANS_SERIF) }
    listOf(
        "monospace", "ui-monospace", "courier", "courier new", "consolas", "monaco", "menlo", "lucida console",
        "andale mono", "source code pro", "fira code", "fira mono", "roboto mono", "ubuntu mono", "dejavu sans mono",
    ).forEach { put(it, BookDocumentFontFamily.GenericFamily.MONOSPACE) }
}
