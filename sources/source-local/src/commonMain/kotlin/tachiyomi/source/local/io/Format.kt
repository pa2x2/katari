package tachiyomi.source.local.io

import app.katari.localtitle.file.ComicFormat
import tachiyomi.core.common.storage.StorageFile

sealed interface Format {
    data class Directory(val file: StorageFile) : Format
    data class Archive(val file: StorageFile) : Format
    data class Epub(val file: StorageFile) : Format

    class UnknownFormatException : Exception()

    companion object {
        fun valueOf(file: StorageFile): Format = if (file.isDirectory) {
            Directory(file)
        } else {
            when (ComicFormat.of(file.name.orEmpty())) {
                ComicFormat.ARCHIVE -> Archive(file)
                ComicFormat.EPUB -> Epub(file)
                null -> throw UnknownFormatException()
            }
        }
    }
}
