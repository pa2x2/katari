package app.katari.core.pdf

import app.katari.core.pdf.outline.PdfOutlineItem
import app.katari.core.pdf.outline.readOutline
import app.katari.core.pdf.page.PdfPage
import app.katari.core.pdf.page.PdfPictureImage
import app.katari.core.pdf.page.readPage
import app.katari.core.pdf.page.renderPage
import app.katari.core.pdf.page.renderPicture
import app.katari.core.pdf.pdfium.PdfiumNative
import app.katari.core.pdf.pdfium.pdfium
import java.io.File

/**
 * An open PDF file. Reading it blocks, and only one thread at a time reads any PDF; what is read stays usable after the
 * file is closed.
 */
class PdfDocument private constructor(
    private var handle: Long,
    private val onClose: PdfiumNative.() -> Unit = {},
) : AutoCloseable {

    val pageCount: Int = pdfium { pageCount(handle) }

    /** The language tag the file declares for its text, as it is written there. */
    val language: String? = pdfium { language(handle) }

    /** What the file says about itself, which is often nothing, or what the program that wrote it was given. */
    val title: String? = information("Title")
    val author: String? = information("Author")
    val subject: String? = information("Subject")

    /** The file's contents list, empty when it has none. */
    fun outline(): List<PdfOutlineItem> = reading { readOutline(it) }

    /** Null when the page is damaged. */
    fun page(index: Int): PdfPage? = reading { readPage(it, index) }

    /** The width and height of the page as it is shown, in points, without reading the page; null when it can't be. */
    fun pageSize(index: Int): FloatArray? = reading { pageSize(it, index) }

    /**
     * The picture at [pictureIndex] of the page's [PdfPage.pictures], in its own resolution or smaller to keep its sides
     * within [maxSide]; null when it can't be drawn.
     */
    fun picture(pageIndex: Int, pictureIndex: Int, maxSide: Int): PdfPictureImage? =
        reading { renderPicture(it, pageIndex, pictureIndex, maxSide) }

    /** The page as it looks printed, as large as fits within [maxSide]; null when it can't be drawn. */
    fun pageImage(index: Int, maxSide: Int): PdfPictureImage? = reading { renderPage(it, index, maxSide) }

    /**
     * Draws the page over the pixels of [argb], which are [width] by [height] without premultiplied alpha, stretched to
     * fill them; false when it can't be drawn.
     */
    fun drawPage(index: Int, argb: IntArray, width: Int, height: Int, annotations: Boolean): Boolean {
        require(argb.size == width * height) { "${argb.size} pixels are not $width by $height" }
        return reading { drawPage(it, index, argb, width, height, annotations) }
    }

    override fun close() = pdfium {
        if (handle != 0L) {
            closeDocument(handle)
            onClose()
        }
        handle = 0L
    }

    private fun information(name: String): String? =
        pdfium { information(handle, name.encodeToByteArray()) }?.trim()?.ifEmpty { null }

    private inline fun <T> reading(block: PdfiumNative.(Long) -> T): T = pdfium {
        check(handle != 0L) { "The PDF is closed" }
        block(handle)
    }

    companion object {
        /** Throws a [PdfOpenException] when [file] can't be read. */
        @Throws(PdfOpenException::class)
        fun open(file: File): PdfDocument = pdfium {
            PdfDocument(opened(openDocument(file.absolutePath.encodeToByteArray())))
        }

        /** The same for the file behind [descriptor], which can be closed afterwards. */
        @Throws(PdfOpenException::class)
        fun open(descriptor: Int): PdfDocument = pdfium {
            val file = openDescriptor(descriptor)
            if (file == 0L) throw PdfOpenException.Unreadable()
            try {
                PdfDocument(opened(openDocumentIn(file))) { closeDescriptor(file) }
            } catch (e: PdfOpenException) {
                closeDescriptor(file)
                throw e
            }
        }

        private fun PdfiumNative.opened(handle: Long): Long {
            if (handle != 0L) return handle
            throw when (lastError()) {
                PASSWORD_ERROR, SECURITY_ERROR -> PdfOpenException.Protected()
                else -> PdfOpenException.Unreadable()
            }
        }

        private const val PASSWORD_ERROR = 4
        private const val SECURITY_ERROR = 5
    }
}
