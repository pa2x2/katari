package app.katari.entry.interactions.book.document.preparation.bookfile

import app.katari.entry.interactions.book.document.model.BookDocument
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent

internal data class PreparedBookFileDocument(
    val document: BookDocument,
    val title: String?,
) {
    val hasReadableContent: Boolean
        get() = document.blocks.any { it.content !is BookDocumentBlockContent.Unsupported }
}
