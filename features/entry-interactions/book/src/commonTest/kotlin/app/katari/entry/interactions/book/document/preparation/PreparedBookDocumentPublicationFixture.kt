package app.katari.entry.interactions.book.document.preparation

import app.katari.entry.interactions.book.document.model.BookDocumentPublicationModel
import app.katari.entry.interactions.book.format.html.prosechapter.parsing.HtmlProseDocumentParser
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.HtmlProseSanitizer
import app.katari.entry.interactions.book.publication.BookPublication
import app.katari.entry.interactions.book.publication.BookReadingDirection
import app.katari.entry.interactions.book.publication.BookResource
import io.mockk.mockk

internal fun preparedDocumentPublication(vararg content: Pair<String, String>): PreparedBookDocumentPublication {
    val documents = content.map { (id, html) ->
        HtmlProseDocumentParser().parse(id, "revision", HtmlProseSanitizer.sanitize(html.encodeToByteArray()))
    }
    return PreparedBookDocumentPublication(
        publication = BookPublication(
            id = "publication",
            revision = "revision",
            title = null,
            languages = emptyList(),
            readingDirection = BookReadingDirection.LEFT_TO_RIGHT,
            navigation = emptyList(),
            readingOrder = documents.map { BookResource(it.resourceId, "text/html", null) },
        ),
        model = BookDocumentPublicationModel(documents),
        resourceLoader = mockk(),
    )
}
