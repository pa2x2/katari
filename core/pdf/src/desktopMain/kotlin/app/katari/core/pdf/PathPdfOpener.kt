package app.katari.core.pdf

import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.toPath

object PathPdfOpener : PdfOpener {
    override fun open(file: StorageFile): PdfDocument = PdfDocument.open(file.toPath().toFile())
}
