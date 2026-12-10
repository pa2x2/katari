package app.katari.entry.interactions.book.document.reader

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import app.katari.entry.interactions.book.document.model.BookDocumentAlignment
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentFontFamily
import app.katari.entry.interactions.reader.settings.BookDocumentFirstLineIndent
import app.katari.entry.interactions.reader.settings.BookDocumentLetterSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentLineSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentMargins
import app.katari.entry.interactions.reader.settings.BookDocumentParagraphSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentTextAlignment
import app.katari.entry.interactions.reader.settings.BookDocumentTextWeight
import app.katari.entry.interactions.reader.settings.BookDocumentWordSpacing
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
    val paragraphSpacing: BookDocumentParagraphSpacing = BookDocumentParagraphSpacing.BOOK,
    val firstLineIndent: BookDocumentFirstLineIndent = BookDocumentFirstLineIndent.BOOK,
    val letterSpacing: BookDocumentLetterSpacing = BookDocumentLetterSpacing.BOOK,
    val textWeight: BookDocumentTextWeight = BookDocumentTextWeight.REGULAR,
    val wordSpacing: BookDocumentWordSpacing = BookDocumentWordSpacing.BOOK,
    val margins: BookDocumentMargins = BookDocumentMargins.BOOK,
    val alignment: BookDocumentTextAlignment = BookDocumentTextAlignment.BOOK,
    val hyphenation: Boolean = true,
    /** The face the reader draws body text in; null keeps the book's faces. */
    val font: FontFamily? = null,
    val readings: Boolean = true,
    /**
     * Whether every line keeps room above it for the readings and emphasis marks drawn over the text. The chapter
     * decides, through [forChapter], so its lines keep one even rhythm whether or not each one has marks.
     */
    val markRoom: Boolean = false,
) {
    /** This typography for the chapter [section] shows: room for marks when the chapter draws any. */
    fun forChapter(section: BookDocumentSection<*>): BookDocumentTypography {
        val room = section.hasEmphasisMarks || (readings && section.hasReadings)
        return if (room == markRoom) this else copy(markRoom = room)
    }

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

    fun lineHeightScale(block: BookDocumentBlock): Float {
        val scale = when {
            block.role.kind == BookDocumentBlockKind.HEADING -> block.style.lineHeightScale
            else -> when (lineSpacing) {
                BookDocumentLineSpacing.BOOK -> block.style.lineHeightScale
                BookDocumentLineSpacing.TIGHT -> 1.3f
                BookDocumentLineSpacing.NORMAL -> 1.5f
                BookDocumentLineSpacing.LOOSE -> 1.8f
            }
        }
        return if (markRoom) scale + BOOK_DOCUMENT_MARK_SCALE else scale
    }

    /** The space [block] keeps above it, in em of the base text size. */
    fun spacingBeforeEm(block: BookDocumentBlock): Float = paragraphSpacingEm(block) ?: block.style.spacingBeforeEm

    /** The space [block] keeps below it, in em of the base text size. */
    fun spacingAfterEm(block: BookDocumentBlock): Float = paragraphSpacingEm(block) ?: block.style.spacingAfterEm

    // Above and below alike, since neighbouring margins overlap into one gap of this size
    private fun paragraphSpacingEm(block: BookDocumentBlock): Float? = when {
        block.role.kind != BookDocumentBlockKind.PARAGRAPH -> null
        else -> when (paragraphSpacing) {
            BookDocumentParagraphSpacing.BOOK -> null
            BookDocumentParagraphSpacing.NONE -> 0f
            BookDocumentParagraphSpacing.SMALL -> 0.5f
            BookDocumentParagraphSpacing.LARGE -> 1.25f
        }
    }

    /**
     * How far the first line of [block] is indented, in em of its own text size. Centred and end-aligned paragraphs,
     * such as scene breaks and signatures, keep the book's, which an indent would push off their place.
     */
    fun firstLineIndentEm(block: BookDocumentBlock): Float {
        val aligned = alignment(block)
        if (block.role.kind != BookDocumentBlockKind.PARAGRAPH ||
            aligned == BookDocumentAlignment.CENTER ||
            aligned == BookDocumentAlignment.END
        ) {
            return block.style.firstLineIndentEm
        }
        return when (firstLineIndent) {
            BookDocumentFirstLineIndent.BOOK -> block.style.firstLineIndentEm
            BookDocumentFirstLineIndent.NONE -> 0f
            BookDocumentFirstLineIndent.SMALL -> 1f
            BookDocumentFirstLineIndent.LARGE -> 2f
        }
    }

    /** The reader's face for [block], or null where the book's stays: headings and monospaced text such as code. */
    fun fontFamily(block: BookDocumentBlock): FontFamily? = font?.takeIf {
        block.role.kind != BookDocumentBlockKind.HEADING && !block.isMonospaced()
    }

    /** Extra space between the letters of [block], in em of its text size; monospaced text keeps the book's. */
    fun letterSpacingEm(block: BookDocumentBlock): Float = when {
        block.role.kind == BookDocumentBlockKind.HEADING || block.isMonospaced() -> block.style.letterSpacingEm
        else -> when (letterSpacing) {
            BookDocumentLetterSpacing.BOOK -> block.style.letterSpacingEm
            BookDocumentLetterSpacing.NORMAL -> 0f
            BookDocumentLetterSpacing.WIDE -> 0.05f
            BookDocumentLetterSpacing.WIDER -> 0.1f
        }
    }

    /** Extra space between the words of [block], in em of its text size; monospaced text keeps its columns. */
    fun wordSpacingEm(block: BookDocumentBlock): Float = when {
        block.role.kind == BookDocumentBlockKind.HEADING || block.isMonospaced() -> block.style.wordSpacingEm
        else -> when (wordSpacing) {
            BookDocumentWordSpacing.BOOK -> block.style.wordSpacingEm
            BookDocumentWordSpacing.NORMAL -> 0f
            BookDocumentWordSpacing.WIDE -> 0.16f
            BookDocumentWordSpacing.WIDER -> 0.32f
        }
    }

    /** Whether long words of [block] break across lines with a hyphen; headings and code keep their words whole. */
    fun hyphenates(block: BookDocumentBlock): Boolean =
        hyphenation && block.role.kind != BookDocumentBlockKind.HEADING && !block.isMonospaced()

    private fun BookDocumentBlock.isMonospaced(): Boolean = role.kind == BookDocumentBlockKind.PREFORMATTED ||
        style.fontFamily == BookDocumentFontFamily.Generic(BookDocumentFontFamily.GenericFamily.MONOSPACE)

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

/** Size of readings and emphasis marks against the text they go with. */
internal const val BOOK_DOCUMENT_MARK_SCALE = 0.5f
