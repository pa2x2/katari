package app.katari.entry.interactions.book.format.pdf.preparation

import app.katari.entry.interactions.book.document.preparation.bookfile.BookFileResources
import app.katari.entry.interactions.book.document.preparation.bookfile.PreparedBookFileDocument
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.PHONE_READER_VIEWPORT
import app.katari.entry.interactions.book.format.pdf.PdfFixtureText
import app.katari.entry.interactions.book.format.pdf.writePdf
import app.katari.entry.interactions.book.preparation.BookRefusedException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.i18n.*
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Puts back together what the pages of a book take apart, where a wrong rule loses or tears text without failing. */
class PdfBookFormatTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `text goes on past the end of a page without what the page adds to it`() = runTest {
        val documents = prepared()

        assertEquals(
            listOf(
                listOf(
                    "The fox kept to the hedge all morning, as the old and well-known tale of the orchard has it, " +
                        "for example when the crows had gone and nothing but the wind went through the grass.",
                    "Crows, drawn from life",
                    "By noon it had gone.",
                ),
                listOf(
                    "The Hens",
                    "Nobody had told the hens about the fox, and so they went on with their well-known ways as before.",
                ),
            ),
            documents.map { document -> document.document.blocks.map { it.plainText } },
        )
    }

    @Test
    fun `the contents list of a book opened again leads into the documents kept from before`() = runTest {
        val documents = prepared()

        PdfBookFormat().open(directory.resolve("book.pdf")).use { book ->
            assertEquals(documents.map { it.document.resourceId }, book.readingOrder(documents).map { it.id })
            val chapter = book.navigation(documents).last()
            assertEquals("Hens" to documents.last().document.resourceId, chapter.title to chapter.target.resourceId)
            assertEquals(
                documents.last().document.blocks.first().id,
                documents.last().document.anchors[chapter.target.fragments.single()]?.blockId,
            )
        }
    }

    /** The stamp is text, so the scan would open as a book of blank chapters. */
    @Test
    fun `a scan with the same stamp on every page is refused`() = runTest {
        val file = directory.resolve("scan.pdf")
        file.writePdf(
            pages = List(4) { listOf(PdfFixtureText(50, 20, 8, "Scanned by the village library")) },
            contents = mapOf("Cover" to 0),
        )

        val refused = PdfBookFormat().open(file).use { book ->
            assertFailsWith<BookRefusedException> {
                book.prepareDocuments("revision", BookFileResources(), PHONE_READER_VIEWPORT) {}
            }
        }
        assertEquals(MR.strings.book_pdf_refused_pictures, refused.explanation)
    }

    /** The headers change with what is on the page, so only the page number in them gives them away. */
    private suspend fun prepared(): List<PreparedBookFileDocument> {
        val file = directory.resolve("book.pdf")
        file.writePdf(
            pages = listOf(
                listOf(
                    PdfFixtureText(50, 570, 10, "The Fox 7"),
                    PdfFixtureText(62, 540, 10, "The fox kept to the hedge all morning, as the old and well-"),
                    PdfFixtureText(50, 528, 10, "known tale of the orchard has it, for example when the crows"),
                    PdfFixtureText(50, 516, 10, "had gone and nothing but the wind went through the gra-"),
                ),
                listOf(
                    PdfFixtureText(50, 570, 10, "8 Crows"),
                    PdfFixtureText(50, 540, 8, "Crows, drawn from life"),
                    PdfFixtureText(50, 516, 10, "ss."),
                    PdfFixtureText(62, 504, 10, "By noon it had gone."),
                ),
                listOf(
                    PdfFixtureText(50, 570, 10, "Hens 9"),
                    PdfFixtureText(50, 536, 16, "The Hens"),
                    PdfFixtureText(62, 510, 10, "Nobody had told the hens about the fox, and so they went on"),
                    PdfFixtureText(50, 498, 10, "with their well-known ways as before."),
                ),
            ),
            contents = mapOf("Foxes" to 0, "Hens" to 2),
        )
        return PdfBookFormat().open(file).use { book ->
            book.prepareDocuments("revision", BookFileResources(), PHONE_READER_VIEWPORT) {}
        }
    }
}
