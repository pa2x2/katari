package app.katari.core.pdf

import app.katari.core.pdf.outline.PdfOutlineItem
import app.katari.core.pdf.outline.readOutline
import app.katari.core.pdf.page.PdfPage
import app.katari.core.pdf.page.PdfPictureImage
import app.katari.core.pdf.page.readPage
import app.katari.core.pdf.page.renderPicture
import app.katari.core.pdf.pdfium.PdfiumNative
import app.katari.core.pdf.pdfium.pdfium
import java.io.File

/**
 * An open PDF file. Reading it blocks, and only one thread at a time reads any PDF; what is read stays usable after the
 * file is closed.
 */
class PdfDocument private constructor(private var handle: Long) : AutoCloseable {

    val pageCount: Int = pdfium { pageCount(handle) }

    /** The language tag the file declares for its text, as it is written there. */
    val language: String? = pdfium { language(handle) }

    /** The file's contents list, empty when it has none. */
    fun outline(): List<PdfOutlineItem> = reading { readOutline(it) }

    /** Null when the page is damaged. */
    fun page(index: Int): PdfPage? = reading { readPage(it, index) }

    /**
     * The picture at [pictureIndex] of the page's [PdfPage.pictures], in its own resolution or smaller to keep its sides
     * within [maxSide]; null when it can't be drawn.
     */
    fun picture(pageIndex: Int, pictureIndex: Int, maxSide: Int): PdfPictureImage? =
        reading { renderPicture(it, pageIndex, pictureIndex, maxSide) }

    override fun close() = pdfium {
        if (handle != 0L) closeDocument(handle)
        handle = 0L
    }

    private inline fun <T> reading(block: PdfiumNative.(Long) -> T): T = pdfium {
        check(handle != 0L) { "The PDF is closed" }
        block(handle)
    }

    companion object {
        /** Throws a [PdfOpenException] when [file] can't be read. */
        fun open(file: File): PdfDocument = pdfium {
            val handle = openDocument(file.absolutePath.encodeToByteArray())
            if (handle == 0L) {
                throw when (lastError()) {
                    PASSWORD_ERROR, SECURITY_ERROR -> PdfOpenException.Protected()
                    else -> PdfOpenException.Unreadable()
                }
            }
            PdfDocument(handle)
        }

        private const val PASSWORD_ERROR = 4
        private const val SECURITY_ERROR = 5
    }
}
