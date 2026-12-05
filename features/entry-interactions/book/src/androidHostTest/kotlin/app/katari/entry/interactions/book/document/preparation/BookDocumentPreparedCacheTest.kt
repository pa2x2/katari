package app.katari.entry.interactions.book.document.preparation

import app.katari.entry.interactions.book.document.model.BookDocument
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentBlockId
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentContent
import app.katari.entry.interactions.book.document.model.BookDocumentPublicationModel
import app.katari.entry.interactions.book.document.model.BookDocumentRichText
import app.katari.entry.interactions.book.document.model.BookDocumentTextRange
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class BookDocumentPreparedCacheTest {
    @Test
    fun `cache restores only an exact publication revision and model schema`() {
        val directory = Files.createTempDirectory("book-document-cache").toFile()
        val cache = BookDocumentPreparedCache(directory)
        val key = BookDocumentPreparedCacheKey("publication", "exact-digest")
        val value = BookDocumentPreparedCacheValue(
            model = BookDocumentPublicationModel(listOf(cachedDocument())),
            documentTitles = mapOf("chapter" to "Chapter"),
        )

        val _ = cache.write(key, value)

        assertEquals(value, cache.read(key))
        assertNull(cache.read(key.copy(revision = "different-digest")))
        assertNull(cache.read(key.copy(modelVersion = key.modelVersion + 1)))
        directory.deleteRecursively()
    }

    private fun cachedDocument(text: String = "Readable text"): BookDocument = BookDocument(
        resourceId = "chapter",
        revision = "exact-digest",
        content = BookDocumentContent(
            text = text,
            blocks = listOf(
                BookDocumentBlock(
                    id = BookDocumentBlockId("paragraph"),
                    role = BookDocumentBlockRole(BookDocumentBlockKind.PARAGRAPH),
                    content = BookDocumentBlockContent.Text(
                        BookDocumentRichText(text, BookDocumentTextRange(0, text.length)),
                    ),
                    plainText = text,
                    sourceFragments = emptyList(),
                    logicalStart = 0,
                    logicalEndExclusive = text.length,
                ),
            ),
            anchors = emptyMap(),
        ),
    )
}
