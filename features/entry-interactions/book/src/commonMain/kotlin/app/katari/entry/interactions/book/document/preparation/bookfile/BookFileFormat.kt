package app.katari.entry.interactions.book.document.preparation.bookfile

import app.katari.entry.interactions.book.format.html.prosechapter.css.CssViewport
import app.katari.entry.interactions.book.preparation.BookPublicationResourceLoader
import app.katari.entry.interactions.book.publication.BookNavigationItem
import app.katari.entry.interactions.book.publication.BookReadingDirection
import app.katari.entry.interactions.book.publication.BookResource
import app.katari.entry.interactions.book.publication.BookWritingMode
import java.io.File

/** A format that keeps a whole book in one file, which [BookFilePreparer] turns into documents. */
internal interface BookFileFormat {
    /** The preparer's identity, see [app.katari.entry.interactions.book.preparation.BookContentPreparer.id]. */
    val id: String

    /** What failure messages call the format. */
    val name: String

    val mediaType: String

    /** Reads what [file] says about the book, before any of its text; throws when it isn't a book of this format. */
    suspend fun open(file: File): OpenedBookFile
}

/** One open book file. Closing it ends what its [resourceLoader] can load. */
internal interface OpenedBookFile : AutoCloseable {
    val languages: List<String>
    val readingDirection: BookReadingDirection?

    /** The writing mode the file declares for the whole book; null leaves it to what most documents declare. */
    val writingMode: BookWritingMode?

    /** The documents read one after another, untitled; each is one of the [documentCount] documents. */
    val readingOrder: List<BookResource>

    /** Every document, those only links lead to included. */
    val documentCount: Int

    /**
     * Converts the document at [index], adding to [resources] what its pictures and fonts need beyond the file itself.
     * Not called when an earlier opening's documents were kept.
     */
    suspend fun prepareDocument(
        index: Int,
        revision: String,
        resources: BookFileResources,
        viewport: CssViewport,
    ): PreparedBookFileDocument

    suspend fun navigation(): List<BookNavigationItem>

    /** Loads the pictures and fonts of this file and those [resources] derived from it. */
    fun resourceLoader(resources: BookFileResources): BookPublicationResourceLoader
}
