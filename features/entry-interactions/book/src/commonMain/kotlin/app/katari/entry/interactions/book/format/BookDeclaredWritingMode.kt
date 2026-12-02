package app.katari.entry.interactions.book.format

import app.katari.entry.interactions.book.publication.BookWritingMode

/**
 * The writing mode a CSS `writing-mode` value, or an EPUB package's `primary-writing-mode`, declares; null for none or
 * one Katari doesn't set, such as `vertical-lr`.
 */
internal fun declaredWritingMode(value: String): BookWritingMode? = when (value.trim().lowercase()) {
    // tb-rl and lr-tb are the values of the SVG 1.1 property older vertical books still use
    "vertical-rl", "tb-rl", "tb" -> BookWritingMode.VERTICAL
    "horizontal-tb", "lr-tb", "lr", "rl-tb", "rl" -> BookWritingMode.HORIZONTAL
    else -> null
}
