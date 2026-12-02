package app.katari.entry.interactions.book.document.model

import app.katari.entry.interactions.book.publication.BookPublicationModel
import app.katari.entry.interactions.book.publication.BookPublicationModelDescriptor
import kotlinx.serialization.Serializable

/** Prepared reflowable publication represented by canonical semantic documents. */
@Serializable
internal data class BookDocumentPublicationModel(
    val documents: List<BookDocument>,
) : BookPublicationModel {
    init {
        require(documents.isNotEmpty()) { "document publication must contain at least one document" }
        require(documents.distinctBy(BookDocument::resourceId).size == documents.size) {
            "document publication resource ids must be unique"
        }
    }

    override val descriptor: BookPublicationModelDescriptor = DESCRIPTOR

    fun document(resourceId: String): BookDocument? = documents.firstOrNull { it.resourceId == resourceId }

    companion object {
        val DESCRIPTOR = BookPublicationModelDescriptor(
            id = "book.document",
            version = 2,
        )
    }
}
