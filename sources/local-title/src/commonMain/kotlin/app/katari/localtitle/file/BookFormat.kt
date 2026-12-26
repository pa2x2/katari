package app.katari.localtitle.file

/** The files that are books, and what the book reader knows each kind by. */
enum class BookFormat(private val extension: String, val mediaType: String) {
    EPUB("epub", "application/epub+zip"),
    PDF("pdf", "application/pdf"),
    ;

    companion object {
        /** Null where a file named [fileName] is no book. */
        fun of(fileName: String): BookFormat? = entries.find { it.extension.equals(extensionOf(fileName), true) }
    }
}
