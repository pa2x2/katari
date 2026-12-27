package app.katari.core.pdf.pdfium

internal actual fun loadPdfiumLibrary() {
    System.loadLibrary(BINDINGS_LIBRARY)
}
