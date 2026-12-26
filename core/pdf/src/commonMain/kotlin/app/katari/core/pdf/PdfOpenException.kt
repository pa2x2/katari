package app.katari.core.pdf

import java.io.IOException

sealed class PdfOpenException(message: String) : IOException(message) {
    /** It needs a password or a form of protection that can't be opened. */
    class Protected : PdfOpenException("The PDF is protected")

    class Unreadable : PdfOpenException("The file isn't a readable PDF")
}
