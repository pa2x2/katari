package app.katari.core.pdf.page

import app.katari.core.pdf.outline.PdfTarget
import app.katari.core.pdf.pdfium.PdfiumNative

/** What a page shows, in the order the file draws it. Places and sizes are in points, 1/72 of an inch. */
class PdfPage internal constructor(
    private val space: PdfPageSpace,
    val text: PdfText,
    val pictures: List<PdfArea>,
    val links: List<PdfLink>,
) {
    val width: Float get() = space.width
    val height: Float get() = space.height

    /** How far below the top of this page [target] is, or null when it means the page as a whole. */
    fun topOf(target: PdfTarget): Float? = space.top(target.x, target.y)
}

internal fun PdfiumNative.readPage(document: Long, index: Int): PdfPage? = withPage(document, index) { page ->
    val (left, bottom, right, top) = pageBox(page)
    val space = PdfPageSpace(left, bottom, right, top, quarterTurns = pageRotation(page))
    PdfPage(
        space = space,
        text = readText(page, space),
        pictures = space.areas(pictureBoxes(page)),
        links = readLinks(document, page, space),
    )
}

internal inline fun <T> PdfiumNative.withPage(document: Long, index: Int, block: (Long) -> T): T? {
    val page = openPage(document, index)
    if (page == 0L) return null
    return try {
        block(page)
    } finally {
        closePage(page)
    }
}
