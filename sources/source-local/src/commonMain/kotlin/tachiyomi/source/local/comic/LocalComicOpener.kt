package tachiyomi.source.local.comic

import app.katari.core.archive.ArchiveOpener
import app.katari.core.archive.openEpub
import app.katari.core.image.decode.isImageFile
import app.katari.localtitle.inside.comic.LocalComicArchive
import app.katari.localtitle.inside.comic.LocalComicEpub
import app.katari.localtitle.inside.comic.LocalComicFile
import tachiyomi.source.local.io.Format

internal class LocalComicOpener(private val archives: ArchiveOpener) {
    /** Throws where the file can't be read as its [format]. */
    fun open(format: Format): LocalComicFile = when (format) {
        is Format.Directory -> LocalComicFolder(format.file)
        is Format.Archive -> LocalComicArchive(archives.open(format.file), ::isImageFile)
        is Format.Epub -> LocalComicEpub(archives.openEpub(format.file))
    }
}
