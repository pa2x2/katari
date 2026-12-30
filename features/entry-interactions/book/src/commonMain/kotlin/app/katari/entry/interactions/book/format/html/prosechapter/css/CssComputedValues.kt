package app.katari.entry.interactions.book.format.html.prosechapter.css

/** Whether a browser would take [value] for [property]; a declaration it wouldn't leaves an earlier one in force. */
internal fun isValidCssValue(property: String, value: String): Boolean {
    val lower = value.trim().lowercase()
    return when (property) {
        in LENGTH_PROPERTIES -> lower in LENGTH_KEYWORDS || resolveCssLength(lower, VALIDITY_BASIS) != null
        in COLOR_PROPERTIES -> lower == "currentcolor" || parseCssColor(lower) != null
        "font-size" ->
            lower in FONT_SIZES || lower == "smaller" || lower == "larger" ||
                resolveCssLength(lower, VALIDITY_BASIS) != null
        "line-height" -> lower == "normal" || lower.toFloatOrNull() != null ||
            resolveCssLength(lower, VALIDITY_BASIS) != null
        "font-weight" -> lower in FONT_WEIGHTS || lower.toFloatOrNull() != null
        "text-align" -> lower.removePrefix("-webkit-") in TEXT_ALIGNMENTS
        "white-space" -> lower in WHITE_SPACES
        else -> true
    }
}

/** The text size [value] gives an element whose parent's is [parentEm], in em of the book's base text size. */
internal fun fontSizeEm(value: String, parentEm: Float, rootEm: Float, viewport: CssViewport): Float? {
    val lower = value.trim().lowercase()
    FONT_SIZES[lower]?.let { return it / CSS_PX_PER_EM }
    if (lower == "smaller") return parentEm / FONT_SIZE_STEP
    if (lower == "larger") return parentEm * FONT_SIZE_STEP
    val length = resolveCssLength(lower, CssLengthBasis(viewport, parentEm, rootEm))
    return if (length is CssLength.Percent) parentEm * length.value / 100f else length?.toEm()
}

/**
 * Turns the winning declarations of an element into the values the document parser reads: every length in one of the
 * units [parseCssLength] knows, so `em` no longer depends on the element, and line height as a bare number.
 */
internal fun Map<String, String>.computed(basis: CssLengthBasis): Map<String, String> = mapValues { (property, value) ->
    when (property) {
        "font-size" -> CssLength.Em(basis.fontSizeEm).toCss()
        "line-height" -> lineHeight(value.trim().lowercase(), basis)
        in LENGTH_PROPERTIES -> {
            val length = resolveCssLength(value, basis)
            when {
                length == null -> value
                // Percentages of the page only stay where the reader can take them from the room a box really has
                length is CssLength.Percent && property !in PERCENTAGE_PROPERTIES ->
                    CssLength.Px(length.value * basis.columnPx / 100f).toCss()
                else -> length.toCss()
            }
        }
        else -> value
    }
}

private fun lineHeight(value: String, basis: CssLengthBasis): String {
    if (value == "normal" || value.toFloatOrNull() != null) return value
    val length = resolveCssLength(value, basis) ?: return value
    val scale = if (length is CssLength.Percent) {
        length.value / 100f
    } else {
        (length.toEm() ?: return value) / basis.fontSizeEm
    }
    return scale.toString()
}

private val SIDES = listOf("top", "right", "bottom", "left")

private val PERCENTAGE_PROPERTIES =
    setOf("margin-left", "margin-right", "width", "max-width", "min-width", "height", "max-height", "flex-basis")

private val LENGTH_PROPERTIES = PERCENTAGE_PROPERTIES + buildSet {
    SIDES.forEach { side ->
        add("margin-$side")
        add("padding-$side")
        add("border-$side-width")
    }
    listOf("top-left", "top-right", "bottom-right", "bottom-left").forEach { add("border-$it-radius") }
    addAll(listOf("text-indent", "letter-spacing", "word-spacing", "row-gap", "column-gap"))
}

private val COLOR_PROPERTIES =
    setOf("color", "background-color", "text-decoration-color") + SIDES.map { "border-$it-color" }

private val LENGTH_KEYWORDS = setOf(
    "auto", "normal", "none", "thin", "medium", "thick", "content", "fit-content", "min-content", "max-content",
    "stretch", "-webkit-fill-available", "-moz-available",
)

/** A browser's keyword sizes in CSS pixels. */
private val FONT_SIZES = mapOf(
    "xx-small" to 9f,
    "x-small" to 10f,
    "small" to 13f,
    "medium" to 16f,
    "large" to 18f,
    "x-large" to 24f,
    "xx-large" to 32f,
    "xxx-large" to 48f,
)
private const val FONT_SIZE_STEP = 1.2f

private val FONT_WEIGHTS = setOf("normal", "bold", "bolder", "lighter")
private val TEXT_ALIGNMENTS =
    setOf("left", "right", "center", "justify", "start", "end", "match-parent", "justify-all", "auto")
private val WHITE_SPACES = setOf("normal", "nowrap", "pre", "pre-wrap", "pre-line", "break-spaces")

// Whether a value is a length doesn't depend on what it is measured against
private val VALIDITY_BASIS = CssLengthBasis(CssViewport(widthPx = 400f, heightPx = 800f), 1f, 1f)
