package app.katari.entry.interactions.book.document.reader.hyphenation

import kotlin.test.Test
import kotlin.test.assertEquals

class BookDocumentWordBreakTest {
    @Test
    fun `a cut inside a word or after a soft hyphen shows a hyphen, one between words or Japanese letters none`() {
        assertEquals(
            listOf(true, true, false, false),
            listOf(
                breaksWordAt("das unregelmäßige", 6),
                breaksWordAt("Trenn­muster", 6),
                breaksWordAt("Tag aus", 4),
                breaksWordAt("黒洞々たる夜", 2),
            ),
        )
    }
}
