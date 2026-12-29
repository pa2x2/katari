package app.katari.core.pdf.page

import app.katari.core.pdf.pdfium.PdfiumNative
import kotlin.math.roundToInt

/** The pixels of a picture or a page row by row, as ARGB without premultiplied alpha. */
class PdfPictureImage internal constructor(val width: Int, val height: Int, val argb: IntArray)

internal fun PdfiumNative.renderPicture(
    document: Long,
    pageIndex: Int,
    pictureIndex: Int,
    maxSide: Int,
): PdfPictureImage? = withPage(document, pageIndex) { page ->
    readImage(renderPicture(document, page, pictureIndex, maxSide))
}

internal fun PdfiumNative.renderPage(document: Long, pageIndex: Int, maxSide: Int): PdfPictureImage? {
    val (pageWidth, pageHeight) = pageSize(document, pageIndex) ?: return null
    val scale = maxSide / maxOf(pageWidth, pageHeight)
    // A page's size comes from the file, which may give it none, or one without an end
    if (pageWidth <= 0f || pageHeight <= 0f || scale <= 0f) return null
    val width = (pageWidth * scale).roundToInt().coerceAtLeast(1)
    val height = (pageHeight * scale).roundToInt().coerceAtLeast(1)
    return PdfPictureImage(width, height, IntArray(width * height) { WHITE })
        .takeIf { drawPage(document, pageIndex, it.argb, width, height, annotations = true) }
}

private const val WHITE = 0xFFFFFFFF.toInt()

private fun PdfiumNative.readImage(picture: Long): PdfPictureImage? {
    if (picture == 0L) return null
    return try {
        PdfPictureImage(pictureWidth(picture), pictureHeight(picture), picturePixels(picture))
    } finally {
        destroyPicture(picture)
    }
}
