package app.katari.entry.interactions.book.format.html.prosechapter.css

/**
 * A CSS length reduced to the three kinds a book layout can honour: absolute lengths in CSS pixels, lengths relative
 * to the book's base text size, and percentages of the containing block.
 */
internal sealed interface CssLength {
    data class Px(val value: Float) : CssLength
    data class Em(val value: Float) : CssLength
    data class Percent(val value: Float) : CssLength

    /** In em of the book's base text size; a percentage has no em value without its container. */
    fun toEm(): Float? = when (this) {
        is Px -> value / CSS_PX_PER_EM
        is Em -> value
        is Percent -> null
    }

    /** In CSS pixels, which the reader draws as density-independent pixels. */
    fun toDp(): Float? = when (this) {
        is Px -> value
        is Em -> value * CSS_PX_PER_EM
        is Percent -> null
    }

    /** As [parseCssLength] reads it. */
    fun toCss(): String = when (this) {
        is Px -> "${value.toCss()}px"
        is Em -> "${value.toCss()}em"
        is Percent -> "${value.toCss()}%"
    }
}

/**
 * Parses a length whose `em` is the book's base text size, as [HtmlProseCss] leaves them on the elements. Lengths as a
 * style sheet writes them go through [resolveCssLength] first.
 */
internal fun parseCssLength(raw: String?): CssLength? {
    val value = raw?.trim()?.lowercase()?.takeIf(String::isNotEmpty) ?: return null
    if (value == "0") return CssLength.Px(0f)
    val (number, unit) = value.numberAndUnit() ?: return null
    return absoluteCssPixels(number, unit)?.let(CssLength::Px) ?: when (unit) {
        "em", "rem" -> CssLength.Em(number)
        "%" -> CssLength.Percent(number)
        else -> null
    }
}

internal fun absoluteCssPixels(number: Float, unit: String): Float? = when (unit) {
    "px" -> number
    "pt" -> number * 4f / 3f
    "pc" -> number * 16f
    "in" -> number * 96f
    "cm" -> number * 96f / 2.54f
    "mm" -> number * 96f / 25.4f
    "q" -> number * 96f / 101.6f
    else -> null
}

/** Splits a lowercase `1.5em` into its number and unit, whose own `e` isn't an exponent. */
internal fun String.numberAndUnit(): Pair<Float, String>? {
    val unitStart = indexOfFirst { it.isLetter() || it == '%' }.takeIf { it > 0 } ?: return null
    val number = substring(0, unitStart).toFloatOrNull()?.takeIf(Float::isFinite) ?: return null
    return number to substring(unitStart)
}

private fun Float.toCss(): String = if (this == toInt().toFloat()) toInt().toString() else toString()

/** Default browser text size, which authored pixel sizes are relative to. */
internal const val CSS_PX_PER_EM = 16f
