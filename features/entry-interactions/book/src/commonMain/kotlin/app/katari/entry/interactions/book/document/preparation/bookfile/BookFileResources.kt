package app.katari.entry.interactions.book.document.preparation.bookfile

import app.katari.entry.interactions.book.document.preparation.BookDocumentCachedRemoteResource
import app.katari.entry.interactions.book.document.preparation.BookDocumentCachedResource
import app.katari.entry.interactions.book.document.preparation.BookDocumentPreparedCacheValue
import app.katari.entry.interactions.book.preparation.BookPublicationResource
import app.katari.entry.interactions.book.preparation.BookRemoteResourceReference
import app.katari.entry.interactions.book.preparation.BookRemoteResourceType

/** What a book file's documents show that the file doesn't hold as they need it, by resource id. */
internal class BookFileResources {
    /** Made while converting the documents. */
    val derived = linkedMapOf<String, BookPublicationResource>()

    /** Left on the web, loaded only with the reader's consent. */
    val remote = linkedMapOf<String, BookRemoteResourceReference>()

    fun addAll(other: BookFileResources) {
        derived += other.derived
        remote += other.remote
    }

    fun cachedDerived(): List<BookDocumentCachedResource> = derived.values.map { resource ->
        BookDocumentCachedResource(resource.resourceId, requireNotNull(resource.mediaType), resource.bytes)
    }

    fun cachedRemote(): List<BookDocumentCachedRemoteResource> = remote.values.map { resource ->
        BookDocumentCachedRemoteResource(resource.resourceId, resource.url, resource.type.name)
    }

    companion object {
        fun of(cached: BookDocumentPreparedCacheValue) = BookFileResources().apply {
            cached.derivedResources.forEach { resource ->
                derived[resource.resourceId] =
                    BookPublicationResource(resource.resourceId, resource.mediaType, resource.bytes)
            }
            cached.remoteResources.forEach { resource ->
                remote[resource.resourceId] = BookRemoteResourceReference(
                    resource.resourceId,
                    resource.url,
                    BookRemoteResourceType.valueOf(resource.type),
                )
            }
        }
    }
}
