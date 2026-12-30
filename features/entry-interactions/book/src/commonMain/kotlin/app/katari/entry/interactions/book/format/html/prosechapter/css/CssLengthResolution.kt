package app.katari.entry.interactions.book.format.html.prosechapter.css

/**
 * What the relative lengths of one element are measured against.
 *
 * @property fontSizeEm the element's own text size, in em of the book's base text size.
 * @property rootFontSizeEm the same for the root element, which `rem` counts in.
 */
internal class CssLengthBasis(val viewport: CssViewport, val fontSizeEm: Float, val rootFontSizeEm: Float) {
    /** Width of the column the reader sets text in, which a page's own content width stands for. */
    val columnPx: Float get() = minOf(viewport.widthPx, MAX_COLUMN_PX) - COLUMN_MARGINS_PX
}

/**
 * Resolves a length as a style sheet writes it, `calc()`, `min()`, `max()` and `clamp()` included, or returns null
 * when it isn't one. A sum of a percentage and a length keeps the percentage: `calc(100% - 2em)` is the whole width.
 */
internal fun resolveCssLength(raw: String, basis: CssLengthBasis): CssLength? {
    val value = raw.trim().lowercase()
    if (value == "0") return CssLength.Px(0f)
    val sum = MathReader(value, basis).read() ?: return null
    return when {
        sum.number != 0f || !sum.isLength -> null
        sum.percent != 0f -> CssLength.Percent(sum.percent)
        sum.em != 0f -> CssLength.Em(sum.em + sum.px / CSS_PX_PER_EM)
        else -> CssLength.Px(sum.px)
    }
}

/** A sum of lengths of each kind, or a bare [number] while it is still a factor. */
private data class CssSum(
    val number: Float = 0f,
    val px: Float = 0f,
    val em: Float = 0f,
    val percent: Float = 0f,
    val isLength: Boolean = true,
) {
    operator fun plus(other: CssSum) = CssSum(
        number + other.number,
        px + other.px,
        em + other.em,
        percent + other.percent,
        isLength || other.isLength,
    )

    operator fun times(factor: Float) = copy(
        number = number * factor,
        px = px * factor,
        em = em * factor,
        percent = percent * factor,
    )

    fun inPx(basis: CssLengthBasis) = number + px + em * CSS_PX_PER_EM + percent * basis.columnPx / 100f
}

private class MathReader(private val text: String, private val basis: CssLengthBasis) {
    private var position = 0

    fun read(): CssSum? = operand()?.takeIf {
        skipSpace()
        position == text.length
    }

    private fun sum(): CssSum? {
        var total = product() ?: return null
        while (true) {
            skipSpace()
            total += when (text.getOrNull(position)) {
                '+' -> next { product() }
                '-' -> next { product() }?.times(-1f)
                else -> return total
            } ?: return null
        }
    }

    private fun product(): CssSum? {
        var total = operand() ?: return null
        while (true) {
            skipSpace()
            when (text.getOrNull(position)) {
                '*' -> {
                    val factor = next { operand() } ?: return null
                    total = if (factor.isLength) factor * total.number else total * factor.number
                }
                '/' -> {
                    val divisor = next { operand() }?.takeIf { !it.isLength && it.number != 0f } ?: return null
                    total *= 1f / divisor.number
                }
                else -> return total
            }
        }
    }

    private fun operand(): CssSum? {
        skipSpace()
        val start = position
        while (position < text.length && text[position] !in " \t\n,()*/" && !isOperatorAt(start)) position++
        val word = text.substring(start, position)
        if (text.getOrNull(position) == '(') {
            position++
            return function(word)
        }
        val (number, unit) = word.toFloatOrNull()?.let { it to "" } ?: word.numberAndUnit() ?: return null
        return measured(number, unit)
    }

    // A sign inside a word belongs to its number only at the start or in an exponent
    private fun isOperatorAt(start: Int) = position > start && text[position] in "+-" && text[position - 1] != 'e'

    private fun function(name: String): CssSum? {
        val arguments = mutableListOf(sum() ?: return null)
        while (text.getOrNull(position) == ',') arguments += next { sum() } ?: return null
        if (text.getOrNull(position++) != ')') return null
        return when (name) {
            "", "calc" -> arguments.singleOrNull()
            "min" -> arguments.minBy { it.inPx(basis) }
            "max" -> arguments.maxBy { it.inPx(basis) }
            "clamp" -> {
                val (least, preferred, most) = arguments.takeIf { it.size == 3 } ?: return null
                val capped = if (preferred.inPx(basis) > most.inPx(basis)) most else preferred
                if (capped.inPx(basis) < least.inPx(basis)) least else capped
            }
            else -> null
        }
    }

    private fun measured(number: Float, unit: String): CssSum? = when (unit) {
        "" -> CssSum(number = number, isLength = false)
        "em" -> CssSum(em = number * basis.fontSizeEm)
        "rem" -> CssSum(em = number * basis.rootFontSizeEm)
        // Both are about half an em in the fonts books use
        "ex", "ch" -> CssSum(em = number * basis.fontSizeEm / 2f)
        "%" -> CssSum(percent = number)
        "vw", "svw", "lvw", "dvw", "vi" -> CssSum(px = number * basis.columnPx / 100f)
        "vh", "svh", "lvh", "dvh", "vb" -> CssSum(px = number * basis.viewport.heightPx / 100f)
        "vmin" -> CssSum(px = number * minOf(basis.columnPx, basis.viewport.heightPx) / 100f)
        "vmax" -> CssSum(px = number * maxOf(basis.columnPx, basis.viewport.heightPx) / 100f)
        else -> absoluteCssPixels(number, unit)?.let { CssSum(px = it) }
    }

    private inline fun <T> next(read: () -> T): T {
        position++
        return read()
    }

    private fun skipSpace() {
        while (text.getOrNull(position)?.isWhitespace() == true) position++
    }
}

private const val MAX_COLUMN_PX = 600f
private const val COLUMN_MARGINS_PX = 40f
