package app.katari.core.pdf.page

import app.katari.core.pdf.pdfium.PdfiumNative

/**
 * A page's characters in the order the file draws them, which is mostly the order they are read in. Between words and
 * lines PDFium adds the spaces and line ends the file leaves out; those have no font, and size 0.
 */
class PdfText internal constructor(
    private val codePoints: IntArray,
    private val places: FloatArray,
    private val upright: BooleanArray,
    private val fontIndexes: IntArray,
    private val fonts: List<PdfFont>,
) {
    val size: Int get() = codePoints.size

    /** U+FFFD for a character the file draws without saying what it stands for. */
    fun codePoint(index: Int): Int = codePoints[index]

    fun left(index: Int): Float = places[index * PLACE_SIZE]

    fun right(index: Int): Float = places[index * PLACE_SIZE + 1]

    /** How far below the top of the page the line the character stands on is. */
    fun baseline(index: Int): Float = places[index * PLACE_SIZE + 2]

    fun fontSize(index: Int): Float = places[index * PLACE_SIZE + 3]

    /** False for text that runs up, down or upside down, such as a note along the margin. */
    fun isUpright(index: Int): Boolean = upright[index]

    fun font(index: Int): PdfFont? = fonts.getOrNull(fontIndexes[index])

    internal companion object {
        const val PLACE_SIZE = 4
    }
}

/**
 * [name] is the PostScript name, which often names the style too, as in `Garamond-Italic`. [weight] is 400 for regular
 * text and 700 for bold, or 0 when the file doesn't say.
 */
data class PdfFont(val name: String, val weight: Int, val isItalic: Boolean, val isMonospaced: Boolean)

internal fun PdfiumNative.readText(page: Long, space: PdfPageSpace): PdfText {
    val codePoints = characters(page)
    val read = characterPlaces(page)
    val fontHandles = characterFonts(page)
    val places = FloatArray(codePoints.size * PdfText.PLACE_SIZE)
    val upright = BooleanArray(codePoints.size)
    for (index in codePoints.indices) {
        val from = index * PdfiumNative.CHARACTER_PLACE_SIZE
        val to = index * PdfText.PLACE_SIZE
        val area = space.area(read[from + 2], read[from + 3], read[from + 4], read[from + 5])
        places[to] = area.left
        places[to + 1] = area.right
        places[to + 2] = space.y(read[from], read[from + 1])
        places[to + 3] = if (fontHandles[index] == 0L) 0f else read[from + 6]
        upright[index] = space.isUpright(read[from + 7], read[from + 8])
    }
    val usedFonts = fontHandles.filter { it != 0L }.distinct()
    val fontIndexes = usedFonts.withIndex().associate { (index, font) -> font to index }
    return PdfText(
        codePoints = codePoints,
        places = places,
        upright = upright,
        fontIndexes = IntArray(fontHandles.size) { fontIndexes[fontHandles[it]] ?: -1 },
        fonts = usedFonts.map(::readFont),
    )
}

private fun PdfiumNative.readFont(font: Long): PdfFont {
    val name = fontName(font)?.decodeToString().orEmpty()
    return PdfFont(
        name = name,
        weight = fontWeight(font),
        // Many files leave the flag out and only name the style.
        isItalic = fontFlags(font).let { it > 0 && it and ITALIC_FLAG != 0 } ||
            name.contains("italic", ignoreCase = true) ||
            name.contains("oblique", ignoreCase = true),
        isMonospaced = isMonospaced(font),
    )
}

/** Measured, as files hardly ever set the flag for it. */
private fun PdfiumNative.isMonospaced(font: Long): Boolean {
    val narrow = advances(font, NARROW_CHARACTERS)
    val wide = advances(font, WIDE_CHARACTERS)
    return narrow.isNotEmpty() && wide.isNotEmpty() && narrow.min() > 0.95f * wide.max()
}

/** Files leave out the characters they don't use. */
private fun PdfiumNative.advances(font: Long, characters: String): List<Float> =
    characters.map { fontAdvance(font, it.code) }.filter { it > 0 }

private const val ITALIC_FLAG = 1 shl 6
private const val NARROW_CHARACTERS = "iljtfr.,:|"
private const val WIDE_CHARACTERS = "mwMWGOQ@"
