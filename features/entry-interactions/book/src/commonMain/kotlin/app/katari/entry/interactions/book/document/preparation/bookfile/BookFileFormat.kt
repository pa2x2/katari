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

    /**
     * Reads what [file] says about the book, before any of its text; throws when it isn't a book of this format. Here
     * and while converting, a [app.katari.entry.interactions.book.preparation.BookRefusedException] tells the reader
     * why a book can't be read.
     */
    suspend fun open(file: File): OpenedBookFile
}

/** One open book file. Closing it ends what its [resourceLoader] can load. */
internal interface OpenedBookFile : AutoCloseable {
    val languages: List<String>
    val readingDirection: BookReadingDirection?

    /** The writing mode the file declares for the whole book; null leaves it to what most documents declare. */
    val writingMode: BookWritingMode?

    /**
     * Converts every document, those only links lead to included, adding to [resources] what their pictures and fonts
     * need beyond the file itself. Not called when an earlier opening's documents were kept, so what the reader asks
     * for afterwards comes from the documents. [onProgress] gets the share done so far, 0..1.
     */
    suspend fun prepareDocuments(
        revision: String,
        resources: BookFileResources,
        viewport: CssViewport,
        onProgress: (Float) -> Unit,
    ): List<PreparedBookFileDocument>

    /** Those of the prepared [documents] read one after another, untitled. */
    fun readingOrder(documents: List<PreparedBookFileDocument>): List<BookResource>

    /** The contents list, leading into the prepared [documents]. */
    suspend fun navigation(documents: List<PreparedBookFileDocument>): List<BookNavigationItem>

    /** Loads the pictures and fonts of this file and those [resources] derived from it. */
    fun resourceLoader(resources: BookFileResources): BookPublicationResourceLoader
}
