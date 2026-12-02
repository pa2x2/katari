package app.katari.entry.interactions.book.document.reader

import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.katari.book.api.document.BookDocumentAlignment
import app.katari.book.api.document.BookDocumentBlock
import app.katari.book.api.document.BookDocumentBlockKind
import app.katari.book.api.document.BookDocumentTextDirection
import app.katari.presentation.kit.content.documentTextStyle

/** Shared typography for selectable text and table geometry measurement. */
internal fun bookDocumentFontSize(block: BookDocumentBlock, textScale: Float, baseFontSizeSp: Float): TextUnit {
    val headingScale = when (block.role.takeIf { it.kind == BookDocumentBlockKind.HEADING }?.level) {
        1 -> 1.5f
        2 -> 1.4f
        3 -> 1.3f
        4 -> 1.2f
        5 -> 1.1f
        else -> 1f
    }
    return (baseFontSizeSp * textScale * block.style.fontSizeScale * headingScale).sp
}

/** [continuesParagraph] says [block] goes on from another page or from beside a float, so its first line is not indented. */
internal fun bookDocumentTextStyle(
    block: BookDocumentBlock,
    fontSize: TextUnit,
    fonts: Map<String, FontFamily>,
    typography: BookDocumentTypography,
    shadow: Shadow? = null,
    continuesParagraph: Boolean = false,
): TextStyle = documentTextStyle(
    fontSize = fontSize,
    lineHeight = fontSize * typography.lineHeightScale(block),
    firstLineIndent = if (continuesParagraph) 0.sp else fontSize * typography.firstLineIndentEm(block),
    bold = block.style.bold || block.role.kind == BookDocumentBlockKind.HEADING,
    fontFamily = typography.fontFamily(block) ?: block.style.fontFamily.toComposeFontFamily(fonts),
    textAlign = when (typography.alignment(block)) {
        BookDocumentAlignment.CENTER -> TextAlign.Center
        BookDocumentAlignment.END -> TextAlign.End
        BookDocumentAlignment.JUSTIFY -> TextAlign.Justify
        BookDocumentAlignment.START, null -> TextAlign.Start
    },
    textDirection = when (block.style.direction) {
        BookDocumentTextDirection.LEFT_TO_RIGHT -> TextDirection.Ltr
        BookDocumentTextDirection.RIGHT_TO_LEFT -> TextDirection.Rtl
        null -> TextDirection.Content
    },
    localeList = block.style.languageTag?.let { language -> LocaleList(Locale(language)) },
    italic = block.style.italic,
    letterSpacing = typography.letterSpacingEm(block).takeIf { it != 0f }?.em ?: TextUnit.Unspecified,
    smallCaps = block.style.smallCaps,
    shadow = shadow,
    hyphenate = typography.alignment(block) == BookDocumentAlignment.JUSTIFY,
)

/**
 * The letter spacing the spaces between words of [block] are drawn with, which widens them by its word spacing: text
 * layout has no word spacing of its own. Unspecified when the words keep the font's spacing.
 */
internal fun BookDocumentTypography.wordSpaceLetterSpacing(block: BookDocumentBlock): TextUnit {
    val word = wordSpacingEm(block)
    return if (word == 0f) TextUnit.Unspecified else (letterSpacingEm(block) + word).em
}
