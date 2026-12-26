package app.katari.entry.interactions.book.format.pdf.block

import app.katari.entry.interactions.book.format.pdf.page.PdfLine

/**
 * Tells whether a hyphen at the end of a line belongs to the word or only divides it, by how the book writes the word
 * elsewhere.
 */
internal class PdfHyphenation(lines: List<PdfLine>) {
    private val words = buildSet {
        var isAfterHyphen = false
        lines.forEach { line ->
            // What stands on either side of a hyphen at the end of a line may be no word.
            WORD.findAll(line.text)
                .filterNot { (isAfterHyphen && it.range.first == 0) || it.value.endsWith('-') }
                .forEach { add(it.value.lowercase()) }
            isAfterHyphen = line.text.endsWith('-')
        }
    }

    /** Whether the hyphen at the end of [line] goes once [next] follows it. */
    fun isDivision(line: String, next: String): Boolean {
        if (!line.endsWith('-') || next.firstOrNull()?.isLowerCase() != true) return false
        val before = LAST_WORD.find(line)?.value.orEmpty().lowercase()
        val after = FIRST_WORD.find(next)?.value.orEmpty()
        val stem = before.dropLast(1)
        return when {
            stem.length < MIN_PART -> false
            before + after in words -> false
            stem + after in words -> true
            // Words with a hyphen of their own are divided there.
            '-' in stem -> false
            else -> stem !in words || after !in words
        }
    }

    private companion object {
        val WORD = Regex("""\p{L}[\p{L}-]*""")
        val LAST_WORD = Regex("""\p{L}[\p{L}-]*$""")
        val FIRST_WORD = Regex("""^\p{L}+""")

        /** Typesetters don't leave a single letter of a word on its line. */
        const val MIN_PART = 2
    }
}
