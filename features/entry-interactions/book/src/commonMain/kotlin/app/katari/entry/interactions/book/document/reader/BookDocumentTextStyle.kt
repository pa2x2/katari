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
import app.katari.entry.interactions.book.document.model.BookDocumentAlignment
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentTextDirection
import app.katari.entry.interactions.book.document.reader.hyphenation.softHyphenOffsets
import app.katari.presentation.kit.content.documentTextStyle
import kotlin.math.roundToInt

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

/**
 * [continuesParagraph] says [block] goes on from another page or from beside a float, so its first line is not indented.
 * [hangingRoom] is how much room there is beside the text for a first line the book pulls back; it never goes further,
 * so its start stays readable where the book's margins aren't drawn.
 */
internal fun bookDocumentTextStyle(
    block: BookDocumentBlock,
    fontSize: TextUnit,
    fonts: Map<String, FontFamily>,
    typography: BookDocumentTypography,
    shadow: Shadow? = null,
    continuesParagraph: Boolean = false,
    hangingRoom: TextUnit = 0.sp,
): TextStyle {
    val letterSpacingEm = typography.letterSpacingEm(block)
    val alignment = typography.alignment(block).takeUnless {
        it == BookDocumentAlignment.JUSTIFY && letterSpacingEm != 0f && !JUSTIFIED_TEXT_KEEPS_LETTER_SPACING
    }
    return documentTextStyle(
        fontSize = fontSize,
        lineHeight = fontSize * typography.lineHeightScale(block),
        firstLineIndent = if (continuesParagraph) {
            0.sp
        } else {
            (fontSize.value * typography.firstLineIndentEm(block)).coerceAtLeast(-hangingRoom.value).sp
        },
        weight = if (block.style.bold || block.role.kind == BookDocumentBlockKind.HEADING) {
            maxOf(BOLD_WEIGHT, typography.textWeight.weight)
        } else {
            typography.textWeight.weight
        },
        fontFamily = typography.fontFamily(block) ?: block.style.fontFamily.toComposeFontFamily(fonts),
        textAlign = when (alignment) {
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
        letterSpacing = letterSpacingEm.takeIf { it != 0f }?.em ?: TextUnit.Unspecified,
        smallCaps = block.style.smallCaps,
        shadow = shadow,
        hyphenate = typography.hyphenates(block),
        roomAboveLines = typography.markRoom,
    )
}

/**
 * What precedes each space between the words of [block] to give it its word spacing: six-per-em spaces, as many as come
 * nearest to it. Spacing that narrows words together has no such space, so the font's spacing stays.
 */
internal fun BookDocumentTypography.wordSpace(block: BookDocumentBlock): String =
    SIX_PER_EM_SPACE.repeat((wordSpacingEm(block) * 6).roundToInt().coerceAtLeast(0))

/** Where words of [text], [block]'s, get soft hyphens for the layout to break them at; see [softHyphenOffsets]. */
internal fun BookDocumentTypography.softHyphens(block: BookDocumentBlock, text: String): IntArray =
    if (hyphenates(block)) softHyphenOffsets(text, block.style.languageTag) else IntArray(0)

internal const val SIX_PER_EM_SPACE = "\u2006"

private const val BOLD_WEIGHT = 700
