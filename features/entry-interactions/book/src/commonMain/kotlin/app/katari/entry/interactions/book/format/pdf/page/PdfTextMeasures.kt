package app.katari.entry.interactions.book.format.pdf.page

import kotlin.math.roundToInt

/** What most of a book's text is set in, which its headings, notes and paragraph breaks differ from. */
internal class PdfTextMeasures(
    val bodySize: Float,
    /** From one line of a paragraph to the next. */
    val lineStep: Float,
) {
    fun isHeading(size: Float): Boolean = size > bodySize * LARGER
    fun isNote(size: Float): Boolean = size * LARGER < bodySize

    companion object {
        /** From here on two sizes are meant to differ. */
        const val LARGER = 1.08f

        /** [pages] each have their lines in reading order. */
        fun of(pages: List<List<PdfLine>>): PdfTextMeasures {
            val lengths = mutableMapOf<Int, Int>()
            pages.forEach { lines -> lines.forEach { lengths.merge(it.size.steps(), it.text.length, Int::plus) } }
            val body = lengths.maxByOrNull { it.value }?.key ?: DEFAULT_SIZE.steps()
            val gaps = pages.flatMap { lines -> lines.filter { it.size.steps() == body }.gaps() }
                .groupingBy { it.steps() }
                .eachCount()
            val size = body / STEPS_PER_POINT
            return PdfTextMeasures(
                bodySize = size,
                lineStep = gaps.filterKeys { it / STEPS_PER_POINT < size * MAX_LINE_STEP }
                    .maxByOrNull { it.value }?.key?.div(STEPS_PER_POINT) ?: (size * DEFAULT_LINE_STEP),
            )
        }

        private fun List<PdfLine>.gaps(): List<Float> =
            zipWithNext { above, below -> below.baseline - above.baseline }.filter { it > 0 }

        private fun Float.steps(): Int = (this * STEPS_PER_POINT).roundToInt()

        private const val STEPS_PER_POINT = 4f
        private const val DEFAULT_SIZE = 12f
        private const val DEFAULT_LINE_STEP = 1.2f
        private const val MAX_LINE_STEP = 3f
    }
}
