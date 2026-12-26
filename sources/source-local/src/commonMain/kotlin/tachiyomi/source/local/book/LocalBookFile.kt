package tachiyomi.source.local.book

import tachiyomi.source.local.LocalEntryMetadata

/** An open book, read for what it says about itself. */
internal interface LocalBookFile : AutoCloseable {
    val title: String?

    /** The picture to show the book with. */
    fun cover(): ByteArray?

    /** Fills in who wrote the book, what it is about and its language, where the file says. */
    fun fillMetadata(entry: LocalEntryMetadata)
}
