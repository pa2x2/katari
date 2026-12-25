package app.katari.core.common.chapter

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A chapter's or volume's number as sources write it, such as "12", "12.5" or "12a", and the decimal that stands for it
 * where numbers are sorted, compared and counted.
 */
object ChapterNumberText {

    /** What tachiyomix sources write for a number they don't know, which the app may then read from the name. */
    const val UNKNOWN = "nan"

    private const val DECIMALS = 3

    private val pattern = Regex("""(-?)0*([0-9]+)(?:\.0+|(\.[0-9]+))?([a-z]?)""", RegexOption.IGNORE_CASE)

    /** [text] without what doesn't change a number, such as "012" or "12.0" for 12; null when it isn't a number. */
    fun normalize(text: String?): String? {
        val (sign, whole, decimals, letter) = pattern.matchEntire(text?.trim().orEmpty())?.destructured ?: return null
        return sign + whole + decimals + letter
    }

    /**
     * The decimal of [text], or null when it isn't a number. A letter only counts without decimals, from .1 for a up to
     * .9 for i: 19a is 19.1, and 1.5a is 1.5.
     */
    fun toDecimal(text: String?): Double? {
        val number = normalize(text) ?: return null
        val letter = number.last().takeIf(Char::isLetter)
        val value = number.removeSuffix(letter?.toString().orEmpty()).toDouble()
        val tenths = letter?.let { it.lowercaseChar() - 'a' + 1 }
        return if (tenths != null && tenths < 10 && '.' !in number) value + tenths / 10.0 else value
    }

    /** [decimal] as a source would write it, or null when it stands for no known number ([isKnown]). */
    fun of(decimal: Double): String? = decimal.takeIf { it.isFinite() && isKnown(it) }?.let(::format)

    /** [decimal] without trailing zeros, rounded so that a number that went through a float reads as it was written. */
    fun format(decimal: Double): String =
        BigDecimal.valueOf(decimal).setScale(DECIMALS, RoundingMode.HALF_EVEN).stripTrailingZeros().toPlainString()

    /** Whether a source gave the number: -1 and below mean it didn't, except -2, which some sources use on purpose. */
    fun isKnown(decimal: Double): Boolean = decimal == -2.0 || decimal > -1.0
}
