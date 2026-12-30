package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.HtmlProseSanitizer
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class HtmlProseParagraphBreaksTest {
    @Test
    fun `chapters that separate paragraphs with blank lines keep them as paragraphs`() {
        // The shape web novel sites serve: loose text in one container, paragraphs split by `<br><br>`, padded with
        // extra breaks and `&nbsp;` lines, and a single `<br>` inside a paragraph for a line of a letter.
        val chapter = """
            <div id="chr-content">
            Chapter 41: The Northern Gate<br><br>
            The gate had not opened in a hundred years.<br><br><br>
            &nbsp;<br>
            “Open it,” she said.<br>“Now.”<br><br>
            <p>He did not move.<br><br>Not yet.</p>
            <h3>Part<br><br>Two</h3>
            </div>
        """.trimIndent()

        val document = HtmlProseDocumentParser().parse(
            "chapter",
            null,
            HtmlProseSanitizer.sanitize(chapter.encodeToByteArray()),
        )

        assertEquals(
            listOf(
                "Chapter 41: The Northern Gate",
                "The gate had not opened in a hundred years.",
                "“Open it,” she said.\n“Now.”",
                "He did not move.",
                "Not yet.",
                "Part\nTwo",
            ),
            document.blocks.map { it.plainText },
        )
    }

    @Test
    fun `blank lines between paragraphs stay blank, and keep the rule between them`() {
        // A site that puts `<br>` or an empty paragraph between `<p>` elements that have margins of their own.
        val chapter = """
            <div style="line-height: 1.5">
            <style>p { margin: 0 0 0.5em }</style>
            <p>Rain fell on the harbour.</p><br>
            <p>No ship had come.</p>
            <p>&nbsp;</p>
            <p>Mira lit the lamp.</p>
            She waited.<br><hr><br>Morning came.
            </div>
        """.trimIndent()

        val document = HtmlProseDocumentParser().parse(
            "chapter",
            null,
            HtmlProseSanitizer.sanitize(chapter.encodeToByteArray()),
        )

        assertEquals(
            listOf(
                "Rain fell on the harbour.",
                "No ship had come.",
                "Mira lit the lamp.",
                "She waited.",
                "",
                "Morning came.",
            ),
            document.blocks.map { it.plainText },
        )
        val gaps = document.blocks.zipWithNext { above, below ->
            maxOf(above.style.spacingAfterEm, below.style.spacingBeforeEm)
        }
        // The margin under the paragraph and a line of 1.5; the empty paragraph adds a margin of its own.
        assertEquals(listOf(2f, 2.5f), gaps.take(2))
    }
}
