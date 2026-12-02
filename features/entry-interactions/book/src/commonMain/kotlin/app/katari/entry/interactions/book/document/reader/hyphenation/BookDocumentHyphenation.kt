package app.katari.entry.interactions.book.document.reader.hyphenation

/*
 * Hyphenation the platform's text layout leaves to the reader. Android's layout hyphenates words and shows a hyphen
 * where a line breaks at a soft hyphen; desktop's Skia does neither, so there the reader puts soft hyphens where a
 * word's language allows a break, and draws the hyphen at each line that breaks at one (hyphenMarks). Where a page or
 * a float cuts a paragraph inside a word, neither layout shows the hyphen at the end of the part before the cut, which
 * it lays out on its own, so the reader draws that one on both (breaksWordAt).
 */

/** Whether a line that breaks at a soft hyphen shows the hyphen without the reader drawing it. */
internal expect val LAYOUT_SHOWS_SOFT_HYPHENS: Boolean

/**
 * The offsets in [text], ascending, before which a soft hyphen lets a word break as the hyphenation patterns of
 * [languageTag] allow, or of the device's language where it is null. None where the layout hyphenates words itself.
 */
internal expect fun softHyphenOffsets(text: String, languageTag: String?): IntArray

/**
 * Whether a paragraph cut at [offset] of [text], where a page or a float cuts it at the end of one of its lines, breaks
 * a word there, so the part before ends with a hyphen: the cut follows a soft hyphen, or falls inside a word of a
 * script that hyphenates. Lines of Chinese, Japanese, Thai and the like break between any two letters, without one.
 */
internal fun breaksWordAt(text: String, offset: Int): Boolean {
    if (offset !in 1 until text.length) return false
    if (text[offset - 1] == SOFT_HYPHEN) return true
    return text[offset - 1].isWordCharacter() && text[offset].isWordCharacter() &&
        Character.UnicodeScript.of(text.codePointBefore(offset)) !in UNHYPHENATED_SCRIPTS &&
        Character.UnicodeScript.of(text.codePointAt(offset)) !in UNHYPHENATED_SCRIPTS
}

/** Whether this character belongs to a word that hyphenation breaks: a letter, a mark on one or a soft hyphen. */
internal fun Char.isWordCharacter(): Boolean = isLetter() || this == SOFT_HYPHEN || when (Character.getType(this)) {
    Character.NON_SPACING_MARK.toInt(),
    Character.COMBINING_SPACING_MARK.toInt(),
    Character.ENCLOSING_MARK.toInt(),
    -> true
    else -> false
}

private val UNHYPHENATED_SCRIPTS = setOf(
    Character.UnicodeScript.HAN,
    Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.HANGUL,
    Character.UnicodeScript.BOPOMOFO,
    Character.UnicodeScript.YI,
    Character.UnicodeScript.THAI,
    Character.UnicodeScript.LAO,
    Character.UnicodeScript.KHMER,
    Character.UnicodeScript.MYANMAR,
    Character.UnicodeScript.TAI_THAM,
    Character.UnicodeScript.TAI_VIET,
    Character.UnicodeScript.NEW_TAI_LUE,
)
