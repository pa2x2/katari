package app.katari.core.pdf.page

import app.katari.core.pdf.pdfium.PdfiumNative

/** A picture's pixels row by row, as ARGB without premultiplied alpha. */
class PdfPictureImage internal constructor(val width: Int, val height: Int, val argb: IntArray)

internal fun PdfiumNative.renderPicture(
    document: Long,
    pageIndex: Int,
    pictureIndex: Int,
    maxSide: Int,
): PdfPictureImage? = withPage(document, pageIndex) { page ->
    val picture = renderPicture(document, page, pictureIndex, maxSide)
    if (picture == 0L) return@withPage null
    try {
        PdfPictureImage(pictureWidth(picture), pictureHeight(picture), picturePixels(picture))
    } finally {
        destroyPicture(picture)
    }
}
