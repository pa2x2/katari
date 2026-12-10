package app.katari.entry.interactions.reader.settings

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/*
 * The book reader's typography choices. Each but the text weight starts at BOOK, which keeps what the book asks for;
 * any other value replaces it for body text, while headings keep the book's own.
 */

enum class BookDocumentLineSpacing(val stringRes: StringResource) {
    BOOK(MR.strings.book_document_reader_typography_book),
    TIGHT(MR.strings.book_document_reader_line_spacing_tight),
    NORMAL(MR.strings.book_document_reader_line_spacing_normal),
    LOOSE(MR.strings.book_document_reader_line_spacing_loose),
}

enum class BookDocumentMargins(val stringRes: StringResource) {
    BOOK(MR.strings.book_document_reader_typography_book),
    NARROW(MR.strings.book_document_reader_margins_narrow),
    NORMAL(MR.strings.book_document_reader_margins_normal),
    WIDE(MR.strings.book_document_reader_margins_wide),
}

/** The space between paragraphs; with any but BOOK, paragraphs meet with this gap whatever the book sets. */
enum class BookDocumentParagraphSpacing(val stringRes: StringResource) {
    BOOK(MR.strings.book_document_reader_typography_book),
    NONE(MR.strings.book_document_reader_paragraph_spacing_none),
    SMALL(MR.strings.book_document_reader_paragraph_spacing_small),
    LARGE(MR.strings.book_document_reader_paragraph_spacing_large),
}

enum class BookDocumentFirstLineIndent(val stringRes: StringResource) {
    BOOK(MR.strings.book_document_reader_typography_book),
    NONE(MR.strings.book_document_reader_first_line_indent_none),
    SMALL(MR.strings.book_document_reader_first_line_indent_small),
    LARGE(MR.strings.book_document_reader_first_line_indent_large),
}

/** NORMAL draws letters as the font sets them, whatever spacing the book adds. */
enum class BookDocumentLetterSpacing(val stringRes: StringResource) {
    BOOK(MR.strings.book_document_reader_typography_book),
    NORMAL(MR.strings.book_document_reader_letter_spacing_normal),
    WIDE(MR.strings.book_document_reader_letter_spacing_wide),
    WIDER(MR.strings.book_document_reader_letter_spacing_wider),
}

/** NORMAL leaves the font's own space between words, whatever spacing the book adds. */
enum class BookDocumentWordSpacing(val stringRes: StringResource) {
    BOOK(MR.strings.book_document_reader_typography_book),
    NORMAL(MR.strings.book_document_reader_word_spacing_normal),
    WIDE(MR.strings.book_document_reader_word_spacing_wide),
    WIDER(MR.strings.book_document_reader_word_spacing_wider),
}

/** LEFT and JUSTIFY apply to paragraphs the book aligns to the start or justifies; centred and end-aligned text stays. */
enum class BookDocumentTextAlignment(val stringRes: StringResource) {
    BOOK(MR.strings.book_document_reader_typography_book),
    LEFT(MR.strings.book_document_reader_text_alignment_left),
    JUSTIFY(MR.strings.book_document_reader_text_alignment_justify),
}

/**
 * How heavy body text is drawn, as a CSS font [weight]; text the book makes bold stays at least bold. A face without
 * the weight is drawn bolder than its own.
 */
enum class BookDocumentTextWeight(val stringRes: StringResource, val weight: Int) {
    REGULAR(MR.strings.book_document_reader_text_weight_regular, 400),
    SEMIBOLD(MR.strings.book_document_reader_text_weight_semibold, 600),
    BOLD(MR.strings.book_document_reader_text_weight_bold, 700),
}

/** How text is set: BOOK as the book's own style declares, lines otherwise; VERTICAL in columns, right to left. */
enum class BookDocumentWriting(val stringRes: StringResource) {
    BOOK(MR.strings.book_document_reader_typography_book),
    HORIZONTAL(MR.strings.book_document_reader_writing_horizontal),
    VERTICAL(MR.strings.book_document_reader_writing_vertical),
}
