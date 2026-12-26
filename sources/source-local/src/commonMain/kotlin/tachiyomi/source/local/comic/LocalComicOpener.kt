package tachiyomi.source.local.comic

import app.katari.core.archive.ArchiveOpener
import app.katari.core.archive.openEpub
import tachiyomi.source.local.io.Format

internal class LocalComicOpener(private val archives: ArchiveOpener, private val comicInfo: ComicInfoReader) {
    /** Throws where the file can't be read as its [format]. */
    fun open(format: Format): LocalComicFile = when (format) {
        is Format.Directory -> LocalComicFolder(format.file, comicInfo)
        is Format.Archive -> LocalComicArchive(archives.open(format.file), comicInfo)
        is Format.Epub -> LocalComicEpub(archives.openEpub(format.file))
    }
}
