package app.katari.entry.interactions.book.format.pdf.page

import app.katari.core.pdf.page.PdfArea

/** A line or a picture of a page. Places are in points from the top left corner of the page. */
internal sealed interface PdfPageItem {
    val pageIndex: Int
    val left: Float
    val right: Float
    val top: Float
    val bottom: Float
}

internal class PdfPicture(
    override val pageIndex: Int,
    /** Its place in the page's [app.katari.core.pdf.page.PdfPage.pictures]. */
    val index: Int,
    area: PdfArea,
) : PdfPageItem {
    override val left = area.left
    override val right = area.right
    override val top = area.top
    override val bottom = area.bottom
}

/** [size] is that of its full-sized text, and [baseline] where that stands. */
internal class PdfLine(
    override val pageIndex: Int,
    override val left: Float,
    override val right: Float,
    val baseline: Float,
    val size: Float,
    val runs: List<PdfRun>,
) : PdfPageItem {
    override val top get() = baseline - size
    override val bottom get() = baseline

    val text = runs.joinToString("", transform = PdfRun::text)

    val isMonospaced get() = runs.all { it.style.isMonospaced || it.text.isBlank() }

    fun startingWith(runs: List<PdfRun>) = PdfLine(pageIndex, left, right, baseline, size, runs + this.runs)
}

internal data class PdfRun(val text: String, val style: PdfTextStyle)

internal fun PdfPageItem.overlapsAcross(other: PdfPageItem): Boolean = left < other.right && other.left < right
