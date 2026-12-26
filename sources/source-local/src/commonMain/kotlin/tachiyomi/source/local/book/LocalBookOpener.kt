package tachiyomi.source.local.book

import app.katari.core.archive.ArchiveOpener
import app.katari.core.archive.openEpub
import app.katari.core.pdf.PdfOpener
import tachiyomi.core.common.storage.StorageFile

internal class LocalBookOpener(private val archives: ArchiveOpener, private val pdfs: PdfOpener) {
    /** Throws where [file] can't be read as a book of its format. */
    fun open(file: StorageFile, format: LocalBookFormat): LocalBookFile = when (format) {
        LocalBookFormat.EPUB -> LocalEpub(archives.openEpub(file))
        LocalBookFormat.PDF -> LocalPdf(pdfs.open(file))
    }
}
