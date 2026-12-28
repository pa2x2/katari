package app.katari.presentation.kit.content

import java.text.BreakIterator

/**
 * The letter that stands for [name] where all of it has no room, with any marks written on it. Brackets and quotes
 * before it are skipped. A name without letters gives its first sign, an empty one a question mark.
 */
fun firstLetter(name: String): String {
    val text = name.trim()
    if (text.isEmpty()) return "?"
    val start = text.indexOfFirst { it.isLetterOrDigit() || it.isSurrogate() }.coerceAtLeast(0)
    val end = BreakIterator.getCharacterInstance().apply { setText(text) }.following(start)
    return text.substring(start, end).uppercase()
}
