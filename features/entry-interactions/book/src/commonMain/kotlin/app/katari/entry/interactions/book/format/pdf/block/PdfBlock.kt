package app.katari.entry.interactions.book.format.pdf.block

import app.katari.entry.interactions.book.format.pdf.page.PdfLine
import app.katari.entry.interactions.book.format.pdf.page.PdfPageItem
import app.katari.entry.interactions.book.format.pdf.page.PdfPicture

internal sealed interface PdfBlock {
    val firstItem: PdfPageItem

    /** How much there is to read in it, in characters. */
    val length: Int
}

internal class PdfPictureBlock(val picture: PdfPicture) : PdfBlock {
    override val firstItem get() = picture
    override val length get() = 0
}

internal class PdfTextBlock(
    val kind: Kind,
    val lines: List<PdfLine>,
    val isCentred: Boolean,
    /** The indices of the lines the author ended where they end, as those of a poem or an address are. */
    val keptLineEnds: Set<Int>,
) : PdfBlock {
    override val firstItem get() = lines.first()
    override val length = lines.sumOf { it.text.length }
    val size get() = lines.first().size

    enum class Kind { HEADING, PARAGRAPH, NOTE, CODE }
}
