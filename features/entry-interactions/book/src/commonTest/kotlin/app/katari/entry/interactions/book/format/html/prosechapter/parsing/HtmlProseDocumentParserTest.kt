package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseChapterContract
import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseLimitExceededException
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.HtmlProseSanitizer
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HtmlProseDocumentParserTest {
    @Test
    fun `a chapter longer than the reader can hold is rejected`() {
        val longText = "<p>${"a".repeat(HtmlProseChapterContract.MAX_CANONICAL_UTF16)}</p>"

        assertFailsWith<HtmlProseLimitExceededException> { parse(longText) }
    }

    @Test
    fun `a page with more styling, nesting or columns than the reader follows still opens with all its text`() {
        val rules = (1..HtmlProseChapterContract.MAX_CSS_RULES + 1).joinToString("") { ".c$it{color:red}" }
        val declarations = "color:red;".repeat(HtmlProseChapterContract.MAX_CSS_DECLARATIONS_PER_RULE + 1)
        // Tags never closed, so each paragraph sits inside all the ones before it
        val unclosed = (1..300).joinToString("") { "<div><i>Line $it" }
        val wideTable = "<table><tr>${(1..250).joinToString("") { "<td>Cell $it</td>" }}</tr></table>"

        assertEquals(listOf("Text"), texts("<style>$rules p{$declarations}</style><p>Text</p>"))
        assertEquals((1..300).map { "Line $it" }, texts(unclosed))
        assertEquals((1..250).map { "Cell $it" }, texts(wideTable))
    }

    private fun texts(html: String) = parse(html).blocks.map { it.plainText }

    private fun parse(html: String) =
        HtmlProseDocumentParser().parse("chapter", null, HtmlProseSanitizer.sanitize(html.encodeToByteArray()))
}
