package app.katari.localtitle.file

/** The files that are a comic's chapter; a folder of pictures is one as well. */
enum class ComicFormat(private vararg val extensions: String) {
    ARCHIVE("zip", "cbz", "rar", "cbr", "7z", "cb7", "tar", "cbt"),
    EPUB("epub"),
    ;

    companion object {
        /** Null where a file named [fileName] is no comic. */
        fun of(fileName: String): ComicFormat? = entries.find { extensionOf(fileName) in it.extensions }
    }
}
