package app.katari.entry.interactions.book.document.reader.hyphenation

/*
 * Hyphenation the platform's text layout leaves to the reader. Android's layout hyphenates words and shows a hyphen
 * where a line breaks at a soft hyphen; desktop's Skia does neither, so there the reader puts soft hyphens where a
 * word's language allows a break, and draws the hyphen at each line that breaks at one (softHyphenMarks).
 */

/** Whether a line that breaks at a soft hyphen shows the hyphen without the reader drawing it. */
internal expect val LAYOUT_SHOWS_SOFT_HYPHENS: Boolean

/**
 * The offsets in [text], ascending, before which a soft hyphen lets a word break as the hyphenation patterns of
 * [languageTag] allow, or of the device's language where it is null. None where the layout hyphenates words itself.
 */
internal expect fun softHyphenOffsets(text: String, languageTag: String?): IntArray
