package app.katari.entry.interactions.book.document.reader.settings

import app.katari.entry.interactions.book.publication.BookWritingMode
import app.katari.entry.interactions.reader.settings.BookDocumentWriting

/** Whether text is set in vertical columns: as the Writing setting picks, or, with Book, as the open book declares. */
internal fun BookDocumentWriting.setsVertically(book: BookWritingMode?): Boolean = when (this) {
    BookDocumentWriting.BOOK -> book == BookWritingMode.VERTICAL
    BookDocumentWriting.HORIZONTAL -> false
    BookDocumentWriting.VERTICAL -> true
}
