package app.katari.core.pdf

import android.content.Context
import android.net.Uri
import tachiyomi.core.common.storage.StorageFile
import java.io.FileNotFoundException

/** Reads the file through the descriptor the content resolver opens, for plain files and documents alike. */
class AndroidPdfOpener(private val context: Context) : PdfOpener {
    override fun open(file: StorageFile): PdfDocument =
        context.contentResolver.openFileDescriptor(Uri.parse(file.uri), "r")
            ?.use { PdfDocument.open(it.fd) }
            ?: throw FileNotFoundException("No descriptor opens the PDF ${file.displayablePath}")
}
