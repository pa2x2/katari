package app.katari.entry.interactions.book.document.reader.hyphenation

/**
 * Frank Liang's hyphenation, as TeX hyphenates: every pattern found in a word gives the gaps between its letters a
 * value, and a word may break at each gap whose highest value is odd. [exceptions] are words listed whole with their
 * breaks, which no pattern decides. A break keeps [leftMin] letters before it and [rightMin] after it.
 *
 * @param patterns whitespace-separated patterns such as `a1b2c`, where `.` stands for a word's edge.
 * @param exceptions whitespace-separated words with a hyphen at each break, such as `ta-ble`.
 */
internal class LiangHyphenator(
    patterns: String,
    exceptions: String,
    private val leftMin: Int,
    private val rightMin: Int,
) {
    private val values = HashMap<String, ByteArray>()
    private val longestPattern: Int
    private val exceptionBreaks = HashMap<String, IntArray>()

    init {
        var longest = 0
        patterns.splitToSequence(' ', '\n', '\t', '\r').filter(String::isNotEmpty).forEach { pattern ->
            val letters = StringBuilder()
            val gaps = ByteArray(pattern.length + 1)
            pattern.forEach { char ->
                if (char in '0'..'9') gaps[letters.length] = (char - '0').toByte() else letters.append(char)
            }
            values[letters.toString()] = gaps.copyOf(letters.length + 1)
            longest = maxOf(longest, letters.length)
        }
        longestPattern = longest
        exceptions.splitToSequence(' ', '\n', '\t', '\r').filter(String::isNotEmpty).forEach { listed ->
            val breaks = mutableListOf<Int>()
            var letters = 0
            listed.forEach { char -> if (char == '-') breaks += letters else letters++ }
            exceptionBreaks[listed.replace("-", "")] = breaks.toIntArray()
        }
    }

    /** The offsets in [word], lowercase, before which it may break, ascending. */
    fun breaks(word: String): IntArray {
        if (word.length < leftMin + rightMin) return NO_BREAKS
        val allowed = exceptionBreaks[word] ?: patternBreaks(word)
        return allowed.filter { it >= leftMin && word.length - it >= rightMin }.toIntArray()
    }

    private fun patternBreaks(word: String): IntArray {
        val edged = ".$word."
        val gaps = ByteArray(edged.length + 1)
        for (start in edged.indices) {
            for (end in start + 1..minOf(start + longestPattern, edged.length)) {
                val found = values[edged.substring(start, end)] ?: continue
                found.forEachIndexed { index, value -> if (value > gaps[start + index]) gaps[start + index] = value }
            }
        }
        // The gap before the word's letter at offset i is the one before the edged word's letter i + 1
        return (1 until word.length).filter { gaps[it + 1] % 2 == 1 }.toIntArray()
    }
}

private val NO_BREAKS = IntArray(0)
