package app.katari.core.pdf.pdfium

import com.sun.jna.Native

internal actual fun loadPdfiumLibrary() {
    // JNA extracts each library to a file of another name, so the bindings find PDFium only among those already loaded.
    listOf("pdfium", BINDINGS_LIBRARY).forEach { library ->
        System.load(Native.extractFromResourcePath(library, PdfiumNative::class.java.classLoader).absolutePath)
    }
}
