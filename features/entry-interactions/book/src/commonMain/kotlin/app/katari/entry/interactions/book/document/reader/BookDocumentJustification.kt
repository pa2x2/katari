package app.katari.entry.interactions.book.document.reader

/**
 * Whether text layout keeps letter spacing on the lines it justifies. Since Android 15, a justified line is drawn
 * without its letter spacing, though it was broken as letter-spaced, so it falls short of the column's edge; letter-
 * spaced text is then aligned to the start instead, keeping the spacing the reader asked for.
 */
internal expect val JUSTIFIED_TEXT_KEEPS_LETTER_SPACING: Boolean
