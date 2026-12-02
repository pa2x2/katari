package app.katari.entry.interactions.book.document.reader.vertical

/**
 * The runs of [text] that stand upright in vertical text, each drawn as one character: Japanese, Chinese and Korean
 * script and the symbols set with them, and one or two digits (or ! and ?) standing alone among them, set across the
 * column as `text-combine-upright` would set a date's day. Everything else, such as a Latin word or a longer number,
 * lies sideways along the column. Marks that join the character before them, such as a variation selector or a
 * combining sound mark, stay with it. Follows the Vertical_Orientation property of Unicode's UAX #50, whose upright
 * and transformed characters stand upright here; the font's vertical forms then turn brackets and dashes.
 */
internal fun uprightRuns(text: CharSequence): List<BookDocumentUprightRun> = buildList {
    var index = 0
    while (index < text.length) {
        val codePoint = text.codePointAtIndex(index)
        val combined = combinedUprightEnd(text, index)
        val run = when {
            combined != null -> BookDocumentUprightRun(index until combined, combined = true)
            codePoint.standsUpright() ->
                BookDocumentUprightRun(
                    index until joinedEnd(text, index + Character.charCount(codePoint)),
                    combined = false,
                )
            else -> null
        }
        if (run == null) {
            index += Character.charCount(codePoint)
        } else {
            add(run)
            index = run.range.last + 1
        }
    }
}

/**
 * Characters of a text that stand upright in vertical text as one: a character with the marks joined to it, or, when
 * [combined], one or two digits (or ! and ?) set across the column in the space of one character.
 */
internal class BookDocumentUprightRun(val range: IntRange, val combined: Boolean)

// One or two digits, ! or ? not touching other Latin letters or digits stand across the column as one character
private fun combinedUprightEnd(text: CharSequence, start: Int): Int? {
    if (!text[start].combinesUpright()) return null
    if (start > 0 && text[start - 1].isLatinWordCharacter()) return null
    var end = start
    while (end < text.length && text[end].combinesUpright()) end++
    if (end - start > MAX_COMBINED_UPRIGHT) return null
    if (end < text.length && text[end].isLatinWordCharacter()) return null
    return end
}

private fun joinedEnd(text: CharSequence, start: Int): Int {
    var end = start
    while (end < text.length) {
        val next = text.codePointAtIndex(end)
        if (!next.joinsPrevious()) break
        end += Character.charCount(next)
        // A zero-width joiner joins the next character too, as in a family emoji
        if (next == ZERO_WIDTH_JOINER && end < text.length) end += Character.charCount(text.codePointAtIndex(end))
    }
    return end
}

private fun CharSequence.codePointAtIndex(index: Int): Int {
    val high = this[index]
    if (high.isHighSurrogate() && index + 1 < length) {
        val low = this[index + 1]
        if (low.isLowSurrogate()) return Character.toCodePoint(high, low)
    }
    return high.code
}

private fun Char.combinesUpright(): Boolean = this in '0'..'9' || this == '!' || this == '?'

private fun Char.isLatinWordCharacter(): Boolean =
    this in '0'..'9' || this in 'a'..'z' || this in 'A'..'Z' || this == '.' || this == ',' || this == ':'

private fun Int.joinsPrevious(): Boolean =
    this == ZERO_WIDTH_JOINER ||
        this in 0x0300..0x036F ||
        this in 0x3099..0x309A ||
        this in 0xFE00..0xFE0F ||
        this in 0xE0100..0xE01EF ||
        this in 0x1F3FB..0x1F3FF ||
        this == 0x20E3

private fun Int.standsUpright(): Boolean = UPRIGHT_RANGES.any { this in it }

// UAX #50's upright (U) and transformed (Tu, Tr) ranges for the scripts and symbols books set vertically
private val UPRIGHT_RANGES = listOf(
    0x00A7..0x00A7, 0x00A9..0x00A9, 0x00AE..0x00AE, 0x00B1..0x00B1, 0x00BC..0x00BE, 0x00D7..0x00D7, 0x00F7..0x00F7,
    0x02EA..0x02EB,
    0x1100..0x11FF,
    0x2016..0x2016, 0x2020..0x2021, 0x2030..0x2031, 0x203B..0x203C, 0x2042..0x2042, 0x2047..0x2049, 0x2051..0x2051,
    0x20DD..0x20E0,
    0x2100..0x2101, 0x2103..0x2109, 0x210F..0x210F, 0x2113..0x2114, 0x2116..0x2117, 0x211E..0x2123,
    0x2125..0x2125, 0x2127..0x2127, 0x2129..0x2129, 0x212E..0x212E, 0x2135..0x213F, 0x2145..0x214A,
    0x214C..0x214D, 0x214F..0x2189, 0x218C..0x218F,
    0x221E..0x221E, 0x2234..0x2235,
    0x2300..0x2307, 0x230C..0x231F, 0x2324..0x2328, 0x232B..0x232B, 0x237D..0x239A, 0x23BE..0x23CD,
    0x23CF..0x23CF, 0x23D1..0x23DB, 0x23E2..0x2422, 0x2424..0x24FF,
    0x25A0..0x2619, 0x2620..0x2767, 0x2776..0x2793,
    0x2B12..0x2B2F, 0x2B50..0x2B59, 0x2BB8..0x2BFF,
    0x2E80..0x2FFF,
    0x3000..0x303F,
    0x3040..0x30FF,
    0x3100..0x312F, 0x3130..0x318F, 0x3190..0x31FF,
    0x3200..0x33FF, 0x3400..0x4DBF, 0x4DC0..0x4DFF, 0x4E00..0x9FFF,
    0xA000..0xA4CF, 0xA960..0xA97F, 0xAC00..0xD7AF, 0xD7B0..0xD7FF,
    0xE000..0xF8FF, 0xF900..0xFAFF,
    0xFE10..0xFE1F, 0xFE30..0xFE4F, 0xFE50..0xFE6F,
    0xFF01..0xFF60, 0xFFE0..0xFFE7,
    0x16FE0..0x18AFF, 0x1B000..0x1B2FF,
    0x1F000..0x1FAFF,
    0x20000..0x3FFFF,
)

private const val ZERO_WIDTH_JOINER = 0x200D
private const val MAX_COMBINED_UPRIGHT = 2
