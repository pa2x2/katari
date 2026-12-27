package tachiyomi.source.local.book

import app.katari.core.archive.ArchiveOpener
import app.katari.core.archive.openEpub
import app.katari.core.pdf.PdfOpener
import app.katari.localtitle.file.BookFormat
import app.katari.localtitle.inside.OpenChapter
import app.katari.localtitle.inside.book.LocalEpub
import tachiyomi.core.common.storage.StorageFile

internal class LocalBookOpener(private val archives: ArchiveOpener, private val pdfs: PdfOpener) {
    /** Throws where [file] can't be read as a book of its format. */
    fun open(file: StorageFile, format: BookFormat): OpenChapter = when (format) {
        BookFormat.EPUB -> LocalEpub(archives.openEpub(file))
        BookFormat.PDF -> LocalPdf(pdfs.open(file))
    }
}
