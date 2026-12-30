package app.katari.entry.interactions.book.document.reader.box

import app.katari.entry.interactions.book.document.reader.BookDocumentTypography
import app.katari.entry.interactions.book.format.html.prosechapter.parsing.HtmlProseDocumentParser
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.HtmlProseSanitizer
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class BookDocumentBlockPlacementTest {
    @Test
    fun `margins that meet leave one gap as wide as the widest unless a border lies between them`() {
        val html = """
            <div style="margin: 16px 0"><p style="margin: 8px 0">A</p><p style="margin: 32px 0">B</p></div>
            <div style="margin: 48px 0; border: 1px solid"><p style="margin: 8px 0">C</p></div>
        """.trimIndent()
        val content =
            HtmlProseDocumentParser().parse("chapter", null, HtmlProseSanitizer.sanitize(html.encodeToByteArray()))
                .content
        val boxes = BookDocumentBoxIndex(content.blocks, content.boxes)

        fun gapsEm(styled: Boolean) = content.blocks.indices
            .map { BookDocumentTypography().placement(boxes, it, styled) }
            .zipWithNext { above, below ->
                above.spacing.bottomEm + above.slices.map { it.bottomMarginEm }.sum() +
                    below.spacing.topEm + below.slices.map { it.topMarginEm }.sum()
            }

        assertEquals(listOf(2f, 3.5f), gapsEm(styled = true))
        assertEquals(listOf(2f, 3f), gapsEm(styled = false))
    }
}
