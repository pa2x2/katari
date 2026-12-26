package tachiyomi.source.local.book

import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.extension

/** The files that are books, and what the book reader knows each kind by. */
internal enum class LocalBookFormat(private val extension: String, val mediaType: String) {
    EPUB("epub", "application/epub+zip"),
    PDF("pdf", "application/pdf"),
    ;

    companion object {
        /** Going by the name of [file]; null where it is no book. */
        fun of(file: StorageFile): LocalBookFormat? = entries.find { it.extension.equals(file.extension, true) }
    }
}
