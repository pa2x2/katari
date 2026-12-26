package app.katari.core.pdf.outline

import app.katari.core.pdf.pdfium.PdfiumNative

/**
 * A place the contents list or a link leads to. Where on the page it is takes the page to tell:
 * [app.katari.core.pdf.page.PdfPageSpace.topOf].
 */
data class PdfTarget(
    val pageIndex: Int,
    internal val x: Float?,
    internal val y: Float?,
)

internal fun PdfiumNative.readTarget(document: Long, destination: Long): PdfTarget? {
    if (destination == 0L) return null
    val page = destinationPage(document, destination).takeIf { it >= 0 } ?: return null
    val (x, y) = destinationPoint(destination)
    return PdfTarget(page, x.takeUnless(Float::isNaN), y.takeUnless(Float::isNaN))
}
