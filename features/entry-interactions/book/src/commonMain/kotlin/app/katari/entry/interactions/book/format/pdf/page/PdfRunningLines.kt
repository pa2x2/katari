package app.katari.entry.interactions.book.format.pdf.page

import kotlin.math.abs

/**
 * Leaves out the headers, footers and page numbers that stand on every page: the outermost lines that come back in the
 * same place on the pages around, with the same text or with a number that counts the pages.
 */
internal fun List<PdfPageContent>.withoutRunningLines(measures: PdfTextMeasures): List<PdfPageContent> {
    var pages = this
    repeat(MAX_LINES_PER_EDGE) {
        val top = pages.runningLines(measures) { lines -> lines.minByOrNull(PdfLine::baseline) }
        val bottom = pages.runningLines(measures) { lines -> lines.maxByOrNull(PdfLine::baseline) }
        val running = top + bottom
        if (running.isEmpty()) return pages
        pages = pages.map { page -> page.copy(lines = page.lines.filterNot(running::contains)) }
    }
    return pages
}

private fun List<PdfPageContent>.runningLines(
    measures: PdfTextMeasures,
    outermost: (List<PdfLine>) -> PdfLine?,
): Set<PdfLine> {
    // A chapter's title stands in the same place wherever a chapter starts.
    val candidates = map { page ->
        outermost(page.lines)?.takeUnless { measures.isHeading(it.size) }?.let(::RunningLineCandidate)
    }
    return candidates.mapIndexedNotNull { index, candidate ->
        if (candidate == null) return@mapIndexedNotNull null
        val around = candidates.subList(maxOf(0, index - PAGES_AROUND), minOf(size, index + PAGES_AROUND + 1))
        candidate.line.takeIf { around.count { it != null && it.runsOnFrom(candidate) } >= MIN_PAGES }
    }.toSet()
}

private class RunningLineCandidate(val line: PdfLine) {
    private val text = line.text.trim()
    private val textWithoutNumbers = text.replace(NUMBER, "#")

    /** How far the numbers it starts and ends with are ahead of the page's place in the file. */
    private val pageOffsets = listOfNotNull(FIRST_WORD.find(text), LAST_WORD.find(text))
        .mapNotNull { it.value.toPageNumber()?.minus(line.pageIndex) }
        .toSet()

    fun runsOnFrom(other: RunningLineCandidate): Boolean =
        abs(line.baseline - other.line.baseline) <= MAX_DISTANCE &&
            (textWithoutNumbers == other.textWithoutNumbers || pageOffsets.any(other.pageOffsets::contains))
}

private fun String.toPageNumber(): Int? = toIntOrNull() ?: lowercase().romanNumber()

private fun String.romanNumber(): Int? {
    val digits = map { ROMAN_DIGITS[it] ?: return null }
    return digits.foldRightIndexed(0) { index, digit, sum ->
        if (digits.getOrElse(index + 1) { 0 } > digit) sum - digit else sum + digit
    }
}

private val NUMBER = Regex("""\d+""")
private val FIRST_WORD = Regex("""^[\da-zA-Z]+""")
private val LAST_WORD = Regex("""[\da-zA-Z]+$""")
private val ROMAN_DIGITS = mapOf('i' to 1, 'v' to 5, 'x' to 10, 'l' to 50, 'c' to 100)
private const val MAX_LINES_PER_EDGE = 2

/** Left and right pages have headers of their own, and a chapter's first page often has none. */
private const val PAGES_AROUND = 4
private const val MIN_PAGES = 3

/** In points. */
private const val MAX_DISTANCE = 3f
