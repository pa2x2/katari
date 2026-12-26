package app.katari.core.pdf.page

import app.katari.core.pdf.pdfium.PdfiumNative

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

internal fun PdfiumNative.renderPage(document: Long, pageIndex: Int, maxSide: Int): PdfPictureImage? =
    withPage(document, pageIndex) { page -> readImage(renderPage(page, maxSide)) }

private fun PdfiumNative.readImage(picture: Long): PdfPictureImage? {
    if (picture == 0L) return null
    return try {
        PdfPictureImage(pictureWidth(picture), pictureHeight(picture), picturePixels(picture))
    } finally {
        destroyPicture(picture)
    }
}
