package app.katari.entry.interactions.book.format.pdf.block

import app.katari.entry.interactions.book.format.pdf.page.PdfLine
import app.katari.entry.interactions.book.format.pdf.page.PdfPageContent
import app.katari.entry.interactions.book.format.pdf.page.PdfPageItem
import app.katari.entry.interactions.book.format.pdf.page.PdfPicture
import app.katari.entry.interactions.book.format.pdf.page.PdfTextMeasures

/**
 * Puts the lines of a book back together into headings and paragraphs. A paragraph goes on past the end of its page or
 * column, and past the pictures and notes there. Each of [starts] begins a block of its own.
 */
internal class PdfBlockBuilder(
    private val measures: PdfTextMeasures,
    private val starts: Set<PdfPageItem>,
) {
    private val blocks = mutableListOf<OpenBlock>()

    fun add(page: PdfPageContent, items: List<PdfPageItem>) {
        val columns = PdfColumns(page.lines, page.space.width, measures)
        items.forEach { item ->
            when (item) {
                is PdfPicture -> blocks += OpenBlock.Picture(item)
                is PdfLine -> add(PlacedLine(item, columns))
            }
        }
    }

    fun build(): List<PdfBlock> = blocks.map { block ->
        when (block) {
            is OpenBlock.Picture -> PdfPictureBlock(block.picture)
            is OpenBlock.Text -> PdfTextBlock(
                kind = block.kind(),
                lines = block.lines.map(PlacedLine::line),
                isCentred = block.lines.all(PlacedLine::isCentred),
                keepsLineEnds = block.keepsLineEnds(),
            )
        }
    }

    private fun add(line: PlacedLine) {
        val block = if (line.line in starts) null else blockContinuedBy(line)
        if (block != null) block.lines += line else blocks += OpenBlock.Text(mutableListOf(line))
    }

    private fun blockContinuedBy(line: PlacedLine): OpenBlock.Text? {
        var pastPicture = false
        for (block in blocks.asReversed()) {
            when (block) {
                is OpenBlock.Picture -> pastPicture = true
                is OpenBlock.Text -> {
                    val previous = block.lines.last()
                    if (previous.line.isAboutAsLargeAs(line.line)) {
                        return block.takeIf { line.continues(previous, block, pastPicture) }
                    }
                    val isNote = previous.line.size < line.line.size && !measures.isHeading(line.line.size)
                    if (!isNote) return null
                }
            }
            if (block.first in starts) return null
        }
        return null
    }

    private fun PlacedLine.continues(previous: PlacedLine, block: OpenBlock.Text, pastPicture: Boolean): Boolean {
        val gap = line.baseline - previous.line.baseline
        val isBelow = line.pageIndex == previous.line.pageIndex && gap > 0
        val step = measures.lineStep * maxOf(1f, line.size / measures.bodySize)
        if (line.isMonospaced || previous.line.isMonospaced) {
            return line.isMonospaced && previous.line.isMonospaced && (!isBelow || gap < step * MAX_CODE_GAP)
        }
        if (isBelow && !pastPicture && gap > step * MAX_GAP) return false
        if (measures.isHeading(line.size)) return isBelow && !pastPicture
        if (BULLET.containsMatchIn(line.text)) return false
        // The entries of a contents page
        val link = line.runs.first().style.link
        if (link != null && previous.line.runs.last().style.link.let { it != null && it != link }) return false
        if (isCentred && previous.isCentred) return isBelow
        if (startsItemAfter(block)) return false
        val hadRoom = previous.hadRoomFor(this, previous.column.width)
        val isFinished = SENTENCE_END.containsMatchIn(previous.line.text)
        if (isIndentedAfter(previous, block)) return !isFinished && !hadRoom
        return !(isFinished && hadRoom)
    }

    /** Whether it goes back to where [block], a list's item whose further lines stand further in, started. */
    private fun PlacedLine.startsItemAfter(block: OpenBlock.Text): Boolean {
        val second = block.lines.getOrNull(1) ?: return false
        val between = (block.lines.first().indent + second.indent) / 2
        return second.isIndentedFrom(block.lines.first()) && indent < between
    }

    private fun PlacedLine.isIndentedAfter(previous: PlacedLine, block: OpenBlock.Text): Boolean {
        // The text of a list's item stands further in than its bullet or number.
        val hangs = LIST_ITEM.containsMatchIn(block.lines.first().line.text)
        return !hangs && isIndentedFrom(previous)
    }

    private fun PlacedLine.isIndentedFrom(other: PlacedLine): Boolean =
        indent > other.indent + measures.bodySize * MIN_INDENT

    private fun OpenBlock.Text.keepsLineEnds(): Boolean {
        // Lines beside a picture or in a quotation keep to a narrower column than the rest of the page.
        val width = lines.maxOf { it.end }
        val ends = lines.zipWithNext { line, next -> line.hadRoomFor(next, width) }
        return ends.isNotEmpty() && ends.count { it } * 2 >= ends.size
    }

    /**
     * Whether the first word of [next] would have fitted on this line in a column of [width], so the line was ended on
     * purpose.
     */
    private fun PlacedLine.hadRoomFor(next: PlacedLine, width: Float): Boolean {
        val word = next.line.text.substringBefore(' ').length + 1
        val wordWidth = (next.line.right - next.line.left) / next.line.text.length * word
        return end + wordWidth < width - measures.bodySize
    }

    private fun PdfLine.isAboutAsLargeAs(other: PdfLine): Boolean =
        maxOf(size, other.size) <= minOf(size, other.size) * PdfTextMeasures.LARGER

    private fun OpenBlock.Text.kind(): PdfTextBlock.Kind {
        val size = first.size
        return when {
            lines.all { it.line.isMonospaced } -> PdfTextBlock.Kind.CODE
            measures.isNote(size) -> PdfTextBlock.Kind.NOTE
            measures.isHeading(size) && lines.sumOf { it.line.text.length } <= MAX_HEADING_LENGTH &&
                lines.any { it.line.text.any(Char::isLetterOrDigit) } -> PdfTextBlock.Kind.HEADING
            else -> PdfTextBlock.Kind.PARAGRAPH
        }
    }

    private class PlacedLine(val line: PdfLine, columns: PdfColumns) {
        val column = columns.of(line)
        val isCentred = columns.isCentred(line)

        /** How far into its column the line starts. */
        val indent get() = line.left - column.left

        /** How far into its column the line goes. */
        val end get() = line.right - column.left
    }

    private sealed interface OpenBlock {
        val first: PdfPageItem

        class Text(val lines: MutableList<PlacedLine>) : OpenBlock {
            override val first get() = lines.first().line
        }

        class Picture(val picture: PdfPicture) : OpenBlock {
            override val first get() = picture
        }
    }

    private companion object {
        /** In steps from line to line. */
        const val MAX_GAP = 1.25f
        const val MAX_CODE_GAP = 2.2f

        /** In sizes of the body text. */
        const val MIN_INDENT = 0.5f
        const val MAX_HEADING_LENGTH = 200

        val SENTENCE_END = Regex("""([.!?:…。！？][)\]]*|['"’”»])\s*$""")
        val BULLET = Regex("""^[•●○◦▪■‣⁃]""")
        val LIST_ITEM = Regex("""^([•●○◦▪■‣⁃–—*-]|\(?\w{1,3}[.)])\s""")
    }
}
