package app.katari.entry.interactions.book.document.reader

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import app.katari.book.api.document.BookDocumentAlignment
import app.katari.book.api.document.BookDocumentBlock
import app.katari.book.api.document.BookDocumentBlockKind
import app.katari.book.api.document.BookDocumentFontFamily
import app.katari.entry.interactions.reader.settings.BookDocumentLineSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentMargins
import app.katari.entry.interactions.reader.settings.BookDocumentTextAlignment
import app.katari.presentation.kit.content.ReadingMargin
import app.katari.presentation.kit.content.ReadingMetrics

/**
 * The reader's typography settings over the book's own. [textScale] scales all publication text while keeping its
 * document-relative sizes; the other settings replace the book's values for body text unless they are BOOK or null. Whatever
 * draws text and whatever measures it off-screen for page breaks read the same value, so pages fit what is drawn.
 */
@Immutable
internal data class BookDocumentTypography(
    val textScale: Float = 1f,
    val lineSpacing: BookDocumentLineSpacing = BookDocumentLineSpacing.BOOK,
    val margins: BookDocumentMargins = BookDocumentMargins.BOOK,
    val alignment: BookDocumentTextAlignment = BookDocumentTextAlignment.BOOK,
    /** The face the reader draws body text in; null keeps the book's faces. */
    val font: FontFamily? = null,
) {
    val blockInset: Dp
        get() = ReadingMetrics.blockInset(
            when (margins) {
                BookDocumentMargins.BOOK -> ReadingMargin.Standard
                BookDocumentMargins.NARROW -> ReadingMargin.Narrow
                BookDocumentMargins.NORMAL -> ReadingMargin.Normal
                BookDocumentMargins.WIDE -> ReadingMargin.Wide
            },
        )

    /** Widest the text column grows on a wide window: a comfortable line of body text at this size, plus the margins. */
    fun columnWidth(density: Density): Dp =
        ReadingMetrics.columnWidth((BOOK_DOCUMENT_BASE_TEXT_SIZE_SP * textScale).sp, blockInset, density)

    fun lineHeightScale(block: BookDocumentBlock): Float = when {
        block.role.kind == BookDocumentBlockKind.HEADING -> block.style.lineHeightScale
        else -> when (lineSpacing) {
            BookDocumentLineSpacing.BOOK -> block.style.lineHeightScale
            BookDocumentLineSpacing.TIGHT -> 1.3f
            BookDocumentLineSpacing.NORMAL -> 1.5f
            BookDocumentLineSpacing.LOOSE -> 1.8f
        }
    }

    /** The space [block] keeps above it, in em of the base text size. */
    fun spacingBeforeEm(block: BookDocumentBlock): Float = block.style.spacingBeforeEm

    /** The space [block] keeps below it, in em of the base text size. */
    fun spacingAfterEm(block: BookDocumentBlock): Float = block.style.spacingAfterEm

    /** The reader's face for [block], or null where the book's stays: headings and monospaced text such as code. */
    fun fontFamily(block: BookDocumentBlock): FontFamily? = font?.takeIf {
        block.role.kind != BookDocumentBlockKind.HEADING &&
            block.style.fontFamily != BookDocumentFontFamily.Generic(BookDocumentFontFamily.GenericFamily.MONOSPACE)
    }

    /** Null when neither the book nor the reader aligns [block], which reads as start-aligned. */
    fun alignment(block: BookDocumentBlock): BookDocumentAlignment? {
        val own = block.style.alignment
        val overridable = own == null || own == BookDocumentAlignment.START || own == BookDocumentAlignment.JUSTIFY
        if (block.role.kind == BookDocumentBlockKind.HEADING || !overridable) return own
        return when (alignment) {
            BookDocumentTextAlignment.BOOK -> own
            BookDocumentTextAlignment.LEFT -> BookDocumentAlignment.START
            BookDocumentTextAlignment.JUSTIFY -> BookDocumentAlignment.JUSTIFY
        }
    }
}

internal val LocalBookDocumentTypography = staticCompositionLocalOf { BookDocumentTypography() }

internal const val BOOK_DOCUMENT_BASE_TEXT_SIZE_SP = 16f
