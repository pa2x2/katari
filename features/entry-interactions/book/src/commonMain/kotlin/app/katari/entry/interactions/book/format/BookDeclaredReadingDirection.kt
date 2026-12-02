package app.katari.entry.interactions.book.format

import app.katari.entry.interactions.book.publication.BookReadingDirection

/**
 * The reading direction a book declares with [value], such as an EPUB spine's `page-progression-direction` or an HTML
 * `dir`; null where it declares none, which leaves the reader's own setting in charge.
 */
internal fun declaredReadingDirection(value: String): BookReadingDirection? = when (value.trim().lowercase()) {
    "rtl" -> BookReadingDirection.RIGHT_TO_LEFT
    "ltr" -> BookReadingDirection.LEFT_TO_RIGHT
    else -> null
}
