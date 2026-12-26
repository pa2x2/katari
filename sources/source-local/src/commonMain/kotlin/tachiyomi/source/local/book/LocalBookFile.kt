package tachiyomi.source.local.book

import app.katari.localtitle.details.LocalTitleDetails

/** An open book, read for what it says about itself. */
internal interface LocalBookFile : AutoCloseable {
    val title: String?

    /** The picture to show the book with. */
    fun cover(): ByteArray?

    /** Who wrote the book, what it is about and its language, where the file says. */
    fun titleInside(): LocalTitleDetails
}
