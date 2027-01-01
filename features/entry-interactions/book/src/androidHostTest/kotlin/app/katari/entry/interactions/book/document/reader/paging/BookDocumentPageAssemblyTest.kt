package app.katari.entry.interactions.book.document.reader.paging

import app.katari.entry.interactions.book.document.reader.BookDocumentViewerFixture
import org.junit.Test
import kotlin.test.assertEquals

internal class BookDocumentPageAssemblyTest : BookDocumentViewerFixture() {
    /** The line ends are those Android gives a hyphenated paragraph and its cuts. */
    @Test
    fun `a cut that wraps into an extra line of its own still fills the page's last line`() {
        val section = chapterSection(chapter(1), listOf("x".repeat(304)))
        val lineEnds = mapOf(
            304 to listOf(46, 92, 138, 184, 227, 270, 304),
            270 to listOf(46, 92, 138, 184, 224, 266, 270),
            266 to listOf(46, 92, 138, 184, 224, 266),
            227 to listOf(46, 92, 138, 184, 227),
            184 to listOf(46, 92, 138, 184),
            138 to listOf(46, 92, 138),
            92 to listOf(46, 92),
            46 to listOf(46),
        )

        val pages = assembleBookDocumentPages(
            items = section.viewerBlocks,
            pageHeight = 6,
            takesOwnPage = { false },
        ) { fragment ->
            val ends = if (fragment.start ==
                0
            ) {
                lineEnds.getValue(fragment.end)
            } else {
                listOf(fragment.end - fragment.start)
            }
            ends.size to ends
        }

        assertEquals(listOf(266, 304), pages.map { it.fragments.single().end })
    }
}
