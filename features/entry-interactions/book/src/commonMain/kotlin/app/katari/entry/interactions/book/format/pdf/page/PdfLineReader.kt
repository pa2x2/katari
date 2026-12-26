package app.katari.entry.interactions.book.format.pdf.page

import app.katari.core.pdf.page.PdfFont
import app.katari.core.pdf.page.PdfPage
import app.katari.core.pdf.page.PdfText
import kotlin.math.abs
import kotlin.math.roundToInt

/** The lines of a page in the order the file draws them. Text that doesn't run from left to right is left out. */
internal fun PdfPage.readLines(pageIndex: Int): List<PdfLine> {
    val lines = mutableListOf<PdfLineCharacters>()
    val styles = mutableMapOf<PdfFont, PdfTextStyle>()
    for (index in 0 until text.size) {
        val codePoint = text.codePoint(index)
        val font = text.font(index)
        if (font == null || Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)) {
            lines.lastOrNull()?.addSpace(isInFile = font != null)
            continue
        }
        if (!text.isUpright(index) || !codePoint.isShown()) continue
        val line = lines.lastOrNull()?.takeIf { it.isContinuedBy(index) }
            ?: PdfLineCharacters(text).also(lines::add)
        line.add(index, styles.getOrPut(font, font::textStyle).copy(link = linkAt(index)))
    }
    return lines.map { it.toLine(pageIndex) }
}

/** Fonts keep icons and pieces of formulas in the private use areas, where no other font has them. */
private fun Int.isShown(): Boolean = !Character.isISOControl(this) && Character.getType(this) != PRIVATE_USE

/** Not told by the file, or in the areas where every font has characters of its own. */
internal fun Int.isUnreadable(): Boolean = this == UNKNOWN || Character.getType(this) == PRIVATE_USE

private fun PdfPage.linkAt(index: Int) = if (links.isEmpty()) {
    null
} else {
    val x = (text.left(index) + text.right(index)) / 2
    val y = text.baseline(index) - text.fontSize(index) * X_HEIGHT / 2
    links.firstOrNull { link ->
        link.areas.any { x in it.left..it.right && y in it.top..it.bottom }
    }?.destination
}

private class PdfLineCharacters(private val text: PdfText) {
    private val characters = mutableListOf<Character>()
    private var pendingSpaces = 0

    fun addSpace(isInFile: Boolean) {
        // The spaces PDFium adds itself stand beside those of the file.
        pendingSpaces = if (isInFile) pendingSpaces + 1 else maxOf(pendingSpaces, 1)
    }

    fun isContinuedBy(index: Int): Boolean {
        val last = characters.last().index
        val lastSize = text.fontSize(last)
        val size = text.fontSize(index)
        val larger = maxOf(lastSize, size)
        if (text.left(index) < text.left(last) - larger * MAX_STEP_BACK) return false
        val distance = abs(text.baseline(index) - text.baseline(last))
        if (distance <= larger * MAX_UNEVENNESS) return true
        return minOf(lastSize, size) / larger in SHIFTED_SIZES && distance <= larger * MAX_SHIFT
    }

    fun add(index: Int, style: PdfTextStyle) {
        val spaces = if (style.isMonospaced) maxOf(pendingSpaces, columnsBefore(index)) else pendingSpaces
        characters += Character(index, spaces, style)
        pendingSpaces = 0
    }

    /** PDFium gives several spaces in a row as one, which would lose the columns of code. */
    private fun columnsBefore(index: Int): Int {
        val last = characters.lastOrNull()?.takeIf { it.style.isMonospaced } ?: return 0
        val width = text.right(index) - text.left(index)
        if (width <= 0) return 0
        return ((text.left(index) - text.right(last.index)) / width).roundToInt().coerceIn(0, MAX_CODE_COLUMNS)
    }

    fun toLine(pageIndex: Int): PdfLine {
        // Small capitals are smaller than the text they belong to, however many of them a line has.
        val size = characters.groupingBy { text.fontSize(it.index) }.eachCount()
            .filterValues { it >= characters.size * MIN_SIZE_SHARE }
            .maxOfOrNull { it.key } ?: text.fontSize(characters.first().index)
        val baseline = text.baseline(characters.first { text.fontSize(it.index) == size }.index)
        val runs = mutableListOf<PdfRun>()
        val run = StringBuilder()
        var runStyle: PdfTextStyle? = null
        characters.forEachIndexed { position, character ->
            val style = character.style.copy(shift = character.shift(size, baseline))
            val spaces = if (position > 0) " ".repeat(character.spacesBefore) else ""
            if (style == runStyle) {
                run.append(spaces)
            } else {
                runStyle?.let { runs += PdfRun(run.toString(), it) }
                run.clear()
                runStyle = style
                // A link or a raised number doesn't take in the space beside it.
                if (spaces.isNotEmpty()) runs += PdfRun(spaces, PdfTextStyle())
            }
            run.appendCodePoint(text.codePoint(character.index))
        }
        runs += PdfRun(run.toString(), checkNotNull(runStyle))
        return PdfLine(
            pageIndex = pageIndex,
            left = characters.minOf { text.left(it.index) },
            right = characters.maxOf { text.right(it.index) },
            baseline = baseline,
            size = size,
            runs = runs,
        )
    }

    private fun Character.shift(lineSize: Float, lineBaseline: Float): PdfTextShift {
        val down = text.baseline(index) - lineBaseline
        return when {
            text.fontSize(index) / lineSize !in SHIFTED_SIZES -> PdfTextShift.NONE
            down < -lineSize * MAX_UNEVENNESS -> PdfTextShift.RAISED
            down > lineSize * MAX_UNEVENNESS -> PdfTextShift.LOWERED
            else -> PdfTextShift.NONE
        }
    }

    private class Character(val index: Int, val spacesBefore: Int, val style: PdfTextStyle)
}

/** The most spaces taken from one gap in code, or from the start of a line of it. */
internal const val MAX_CODE_COLUMNS = 80

private const val UNKNOWN = 0xFFFD
private const val PRIVATE_USE = Character.PRIVATE_USE.toInt()

// Shares of the text size
private const val X_HEIGHT = 0.5f
private const val MAX_UNEVENNESS = 0.12f
private const val MAX_SHIFT = 0.6f

/**
 * Measured between where characters start, as those of a ligature all have the place of the whole. Text further back
 * than this is another line or column.
 */
private const val MAX_STEP_BACK = 0.5f

private const val MIN_SIZE_SHARE = 0.1f

/** A note's number or an index next to the text it stands beside. A drop capital is larger yet. */
private val SHIFTED_SIZES = 0.45f..0.92f
