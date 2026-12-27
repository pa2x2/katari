package app.katari.entry.interactions.book.format.pdf.page

import app.katari.entry.interactions.book.preparation.BookRefusedException
import tachiyomi.i18n.*

/** Refuses a book there is hardly any text to show of. Its running headers and footers have to be gone by now. */
internal fun List<PdfPageContent>.requireReadableText() {
    val pagesWithoutText = count { it.lines.isEmpty() && it.unreadableCharacters == 0 }
    if (pagesWithoutText > size / 2) throw BookRefusedException(MR.strings.book_pdf_refused_pictures)

    val unreadable = sumOf(PdfPageContent::unreadableCharacters)
    val characters = sumOf { page -> page.lines.sumOf { line -> line.text.count { !it.isWhitespace() } } }
    if (unreadable > characters * MAX_UNREADABLE_SHARE) {
        throw BookRefusedException(MR.strings.book_pdf_refused_unreadable)
    }
}

/** One in every five letters would leave hardly a word whole. Ordinary books stay under one in a hundred. */
private const val MAX_UNREADABLE_SHARE = 0.2f
