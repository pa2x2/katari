package app.katari.core.pdf

import app.katari.core.common.platform.PlatformFacility
import tachiyomi.core.common.storage.StorageFile

/** Opens a PDF where it lies, which PDFium reads from the platform's own handle on the file. */
@PlatformFacility
fun interface PdfOpener {
    /** Throws a [PdfOpenException] when [file] can't be read. */
    fun open(file: StorageFile): PdfDocument
}
