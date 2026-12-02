package app.katari.entry.interactions.book.document.reader.paging

import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentBlockId
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentFlowStyle
import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyle
import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyleRange
import app.katari.entry.interactions.book.document.model.BookDocumentLink
import app.katari.entry.interactions.book.document.model.BookDocumentLinkTarget
import app.katari.entry.interactions.book.document.model.BookDocumentRichText
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.document.model.BookDocumentTextDirection
import app.katari.entry.interactions.book.document.model.BookDocumentTextRange
import org.junit.Test
import kotlin.test.assertEquals

class BookDocumentPageTextSliceTest {
    @Test
    fun continued_paragraph_keeps_link_style_and_language_ranges() {
        val text = "before linked words after"
        val link = BookDocumentLink(7, 19, BookDocumentLinkTarget.Anchor("note"))
        val emphasis = BookDocumentInlineStyleRange(7, 19, BookDocumentInlineStyle(bold = true))
        val block = BookDocumentBlock(
            id = BookDocumentBlockId("paragraph"),
            role = BookDocumentBlockRole(BookDocumentBlockKind.PARAGRAPH),
            content = BookDocumentBlockContent.Text(
                BookDocumentRichText(text, BookDocumentTextRange(0, text.length), listOf(link), listOf(emphasis)),
            ),
            plainText = text,
            sourceFragments = listOf("paragraph-anchor"),
            style = BookDocumentStyle(
                flow = BookDocumentFlowStyle(
                    firstLineIndentEm = 2f,
                    spacingBeforeEm = 1f,
                    lineHeightScale = 1.8f,
                    direction = BookDocumentTextDirection.RIGHT_TO_LEFT,
                    languageTag = "ar",
                ),
            ),
            logicalStart = 5,
            logicalEndExclusive = 5 + text.length,
        )
        val continued = block.pageTextSlice("head $text", 10, text.length)
        assertEquals("ked words after", (continued.content as BookDocumentBlockContent.Text).value.text)
        assertEquals(listOf(link.copy(start = 0, endExclusive = 9)), continued.links)
        assertEquals(listOf(emphasis.copy(start = 0, endExclusive = 9)), continued.inlineStyles)
        assertEquals(15, continued.logicalStart)
        assertEquals(block.id, continued.id)
        assertEquals(block.style, continued.style)
    }
}
