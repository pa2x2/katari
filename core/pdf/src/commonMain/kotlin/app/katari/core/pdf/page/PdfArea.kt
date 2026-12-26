package app.katari.core.pdf.page

/** A rectangle in points from the top left corner of the page as it is shown. */
data class PdfArea(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}
