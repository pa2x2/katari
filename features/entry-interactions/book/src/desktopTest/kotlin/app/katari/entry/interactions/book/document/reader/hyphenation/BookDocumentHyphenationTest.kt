package app.katari.entry.interactions.book.document.reader.hyphenation

import kotlin.test.Test
import kotlin.test.assertEquals

class BookDocumentHyphenationTest {
    @Test
    fun `words break where their language's patterns and exceptions say, and a book's own soft hyphens stay alone`() {
        assertEquals("hy-phen-ation and ta-ble", hyphenated("hyphenation and table", "en-US"))
        assertEquals("Sil-ben-tren-nung", hyphenated("Silbentrennung", "de-AT"))
        assertEquals("Trenn­muster", hyphenated("Trenn­muster", "de"))
        assertEquals("Silbentrennung", hyphenated("Silbentrennung", "ar"))
    }

    private fun hyphenated(text: String, language: String): String {
        val offsets = softHyphenOffsets(text, language).toSet()
        return buildString {
            text.forEachIndexed { index, char ->
                if (index in offsets) append('-')
                append(char)
            }
        }
    }
}
