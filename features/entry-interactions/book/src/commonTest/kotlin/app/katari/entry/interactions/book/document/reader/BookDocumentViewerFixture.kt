package app.katari.entry.interactions.book.document.reader

import app.katari.entry.interactions.book.document.model.BookDocument
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentBlockId
import app.katari.entry.interactions.book.document.model.BookDocumentBlockKind
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentContent
import app.katari.entry.interactions.book.document.model.BookDocumentPosition
import app.katari.entry.interactions.book.document.model.BookDocumentRichText
import app.katari.entry.interactions.book.document.model.BookDocumentTextRange
import app.katari.entry.interactions.book.document.render.PreparedBookDocument
import tachiyomi.domain.entry.model.EntryChapter
internal abstract class BookDocumentViewerFixture {
    protected fun section(owner: String, texts: List<String>): BookDocumentSection<String> =
        textSection(owner, texts)

    protected fun chapter(id: Long): EntryChapter = EntryChapter.create().copy(id = id, name = "Chapter $id")

    protected fun chapterSection(chapter: EntryChapter, texts: List<String>): BookDocumentSection<EntryChapter> =
        textSection(chapter, texts)

    private fun <T> textSection(owner: T, texts: List<String>): BookDocumentSection<T> {
        var offset = 0
        val blocks = texts.mapIndexed { index, text ->
            if (index > 0) offset += 2
            val start = offset
            offset += text.length
            BookDocumentBlock(
                id = BookDocumentBlockId("block-$index"),
                role = BookDocumentBlockRole(BookDocumentBlockKind.PARAGRAPH),
                content = BookDocumentBlockContent.Text(
                    BookDocumentRichText(
                        text = text,
                        range = BookDocumentTextRange(0, text.length),
                    ),
                ),
                plainText = text,
                sourceFragments = emptyList(),
                logicalStart = start,
                logicalEndExclusive = offset,
            )
        }
        val document = BookDocument(
            resourceId = "shared-resource",
            revision = "r1",
            content = BookDocumentContent(
                text = texts.joinToString("\n\n"),
                blocks = blocks,
                anchors = emptyMap(),
            ),
        )
        val prepared = PreparedBookDocument(document)
        return BookDocumentSection(
            key = owner.toString(),
            owner = owner,
            document = prepared,
            initialPosition = BookDocumentPosition(blocks.first().id, 0),
            resourceLoader = null,
        )
    }
}
