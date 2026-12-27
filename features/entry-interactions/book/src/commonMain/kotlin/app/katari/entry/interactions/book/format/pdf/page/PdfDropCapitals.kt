package app.katari.entry.interactions.book.format.pdf.page

/** Puts the large letters some chapters begin with, which files draw as lines of their own, back before their word. */
internal fun List<PdfLine>.withDropCapitalsJoined(measures: PdfTextMeasures): List<PdfLine> {
    val capitals = filter { it.isDropCapital(measures) }
    if (capitals.isEmpty()) return this
    val lines = toMutableList()
    capitals.forEach { capital ->
        val beside = lines.filter { line ->
            line.size < capital.size / 2 && line.left >= capital.left && line.left < capital.right + capital.size &&
                line.baseline > capital.top && line.baseline <= capital.baseline
        }.minByOrNull(PdfLine::baseline) ?: return@forEach
        val style = beside.runs.first().style
        lines[lines.indexOf(beside)] = beside.startingWith(listOf(PdfRun(capital.text, style)))
        lines -= capital
    }
    return lines
}

private fun PdfLine.isDropCapital(measures: PdfTextMeasures): Boolean =
    size > measures.bodySize * MIN_SIZE && text.count(Char::isLetter) == 1 && text.length <= MAX_LENGTH

/** In sizes of the body text. */
private const val MIN_SIZE = 1.8f

/** A letter and the quotation mark before it. */
private const val MAX_LENGTH = 2
