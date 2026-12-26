package app.katari.entry.interactions.book.document.preparation.bookfile

import app.katari.book.api.BookContentDescriptor
import app.katari.book.api.BookResourceAvailability
import app.katari.entry.interactions.book.content.BookContentSession
import app.katari.entry.interactions.book.content.BookResourceCacheState
import app.katari.entry.interactions.book.content.BookResourceCapability
import app.katari.entry.interactions.book.content.MaterializedBookResource
import app.katari.entry.interactions.book.content.normalizedBookContentLanguages
import app.katari.entry.interactions.book.content.normalizedBookMediaType
import app.katari.entry.interactions.book.document.model.BookDocumentPublicationModel
import app.katari.entry.interactions.book.document.preparation.BookDocumentPreparedCache
import app.katari.entry.interactions.book.document.preparation.BookDocumentPreparedCacheKey
import app.katari.entry.interactions.book.document.preparation.BookDocumentPreparedCacheValue
import app.katari.entry.interactions.book.document.preparation.PreparedBookDocumentPublication
import app.katari.entry.interactions.book.document.resource.BookPublicationResourceGatewayFactory
import app.katari.entry.interactions.book.format.html.prosechapter.css.CssViewport
import app.katari.entry.interactions.book.format.html.prosechapter.sanitization.currentReaderViewport
import app.katari.entry.interactions.book.preparation.BookContentPreparer
import app.katari.entry.interactions.book.preparation.BookOpeningProgress
import app.katari.entry.interactions.book.preparation.BookPreparationResult
import app.katari.entry.interactions.book.preparation.BookRefusedException
import app.katari.entry.interactions.book.preparation.bookNotGiven
import app.katari.entry.interactions.book.publication.BookFailure
import app.katari.entry.interactions.book.publication.BookFailureReason
import app.katari.entry.interactions.book.publication.BookNavigationItem
import app.katari.entry.interactions.book.publication.BookPublication
import app.katari.entry.interactions.book.publication.BookResource
import app.katari.entry.interactions.book.publication.BookWritingMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Opens a book kept in one file, whatever its [format]: fetches the file, converts its documents or restores them from
 * the last opening, and hands both to the reader as one publication that closes the file with it.
 */
internal class BookFilePreparer(
    private val format: BookFileFormat,
    private val preparedCache: BookDocumentPreparedCache? = null,
    private val resourceGatewayFactory: BookPublicationResourceGatewayFactory? = null,
    private val viewport: () -> CssViewport = ::currentReaderViewport,
) : BookContentPreparer {
    override val id = format.id
    override val outputModel = BookDocumentPublicationModel.DESCRIPTOR

    override fun supports(descriptor: BookContentDescriptor): Boolean =
        descriptor.format.substringBefore(';').trim().equals(format.mediaType, true) &&
            descriptor.protection.equals("none", true)

    override suspend fun prepare(
        content: BookContentSession,
        onProgress: (BookOpeningProgress) -> Unit,
    ): BookPreparationResult {
        if (!supports(content.descriptor)) {
            return failure(BookFailureReason.FORMAT_UNSUPPORTED, "Unsupported ${format.name} descriptor")
        }
        val resourceId = content.primaryResourceIds.singleOrNull()
            ?: return failure(
                BookFailureReason.MALFORMED_CONTENT,
                "A book in ${format.name} must declare exactly one primary resource",
            )
        var ownedFile: OpenedBookFile? = null
        var ownedMaterialization: MaterializedBookResource? = null
        return try {
            val resource = content.getResource(resourceId).getOrElse { return it.bookNotGiven() }
            require(
                resource.availability == BookResourceAvailability.UNKNOWN ||
                    resource.availability == BookResourceAvailability.AVAILABLE,
            ) { "The ${format.name} is not currently readable" }
            require(BookResourceCapability.MATERIALIZE in resource.capabilities) {
                "The ${format.name} cannot be materialized for reading"
            }
            require(resource.mediaType.normalizedBookMediaType()?.let { it == format.mediaType } != false) {
                "The primary resource is not in ${format.name}"
            }
            val fetched = resource.cacheState != BookResourceCacheState.CACHED
            val materialized = content.materializeResource(resourceId) { bytesRead, totalBytes ->
                if (fetched) {
                    onProgress(
                        BookOpeningProgress.Downloading(
                            totalBytes?.takeIf { it > 0 }?.let { (bytesRead.toFloat() / it).coerceIn(0f, 1f) },
                        ),
                    )
                }
            }.getOrElse { return it.bookNotGiven() }
            ownedMaterialization = materialized
            val contentDigest = withContext(Dispatchers.IO) { materialized.file.sha256() }
            val file = format.open(materialized.file)
            ownedFile = file
            val pageViewport = viewport()
            val cacheKey = BookDocumentPreparedCacheKey(
                publicationId = content.publicationId,
                revision = contentDigest,
                viewportWidth = pageViewport.widthPx.toInt(),
            )
            val cached = withContext(Dispatchers.IO) {
                preparedCache?.read(cacheKey) { fraction -> onProgress(BookOpeningProgress.Restoring(fraction)) }
            }
            val resources = cached?.let(BookFileResources::of) ?: BookFileResources()
            val preparedDocuments = cached?.model?.documents?.map { document ->
                PreparedBookFileDocument(document, title = cached.documentTitles[document.resourceId])
            } ?: file.prepareDocuments(contentDigest, resources, pageViewport) { fraction ->
                onProgress(BookOpeningProgress.Preparing(fraction))
            }.also { generated ->
                if (preparedCache != null) onProgress(BookOpeningProgress.Saving)
                withContext(Dispatchers.IO) {
                    val _ = preparedCache?.write(
                        cacheKey,
                        BookDocumentPreparedCacheValue(
                            model = BookDocumentPublicationModel(generated.map(PreparedBookFileDocument::document)),
                            documentTitles = generated.associate { it.document.resourceId to it.title },
                            derivedResources = resources.cachedDerived(),
                            remoteResources = resources.cachedRemote(),
                        ),
                    )
                }
            }
            val readingOrder = file.readingOrder(preparedDocuments)
            val readingOrderIds = readingOrder.map(BookResource::id).toSet()
            require(preparedDocuments.any { it.hasReadableContent && it.document.resourceId in readingOrderIds }) {
                "The ${format.name} contains no readable linear documents"
            }
            val titles = preparedDocuments.associate { it.document.resourceId to it.title?.withoutEnclosingQuotes() }
            val publication = BookPublication(
                id = content.publicationId,
                revision = contentDigest,
                title = null,
                languages = (file.languages + content.languages).normalizedBookContentLanguages(),
                readingDirection = file.readingDirection,
                readingOrder = readingOrder.map { it.copy(title = titles[it.id]) },
                navigation = file.navigation(preparedDocuments).withDocumentTitles(titles),
                writingMode = file.writingMode ?: preparedDocuments.mostDeclaredWritingMode(readingOrderIds),
            )
            val fileResourceLoader = file.resourceLoader(resources)
            val resourceLoader = if (resources.remote.isNotEmpty()) {
                requireNotNull(resourceGatewayFactory) { "No remote publication resource gateway is available" }
                    .create(content.publicationId, contentDigest, fileResourceLoader, resources.remote.values)
            } else {
                fileResourceLoader
            }
            val prepared = PreparedBookDocumentPublication(
                publication = publication,
                model = BookDocumentPublicationModel(preparedDocuments.map(PreparedBookFileDocument::document)),
                resourceLoader = resourceLoader,
                locatorRevision = contentDigest,
                requiredResourceIds = emptySet(),
                resourceRequirements = emptyMap(),
                closeAction = {
                    file.close()
                    materialized.close()
                },
            )
            ownedFile = null
            ownedMaterialization = null
            BookPreparationResult.Success(prepared)
        } catch (error: CancellationException) {
            throw error
        } catch (error: BookRefusedException) {
            BookPreparationResult.Refused(error.explanation)
        } catch (error: IllegalArgumentException) {
            failure(BookFailureReason.MALFORMED_CONTENT, error.message ?: "The ${format.name} is malformed")
        } catch (error: Exception) {
            failure(BookFailureReason.MALFORMED_CONTENT, error.message ?: "The ${format.name} could not be prepared")
        } finally {
            ownedFile?.close()
            ownedMaterialization?.close()
        }
    }

    private fun failure(reason: BookFailureReason, message: String) =
        BookPreparationResult.Failure(BookFailure(reason, message))
}

private fun List<BookNavigationItem>.withDocumentTitles(titles: Map<String, String?>): List<BookNavigationItem> =
    map { item ->
        item.copy(
            title = item.title ?: titles[item.target.resourceId],
            children = item.children.withDocumentTitles(titles),
        )
    }

/**
 * A document `<title>` is metadata, not prose, yet generators such as Project Gutenberg's
 * Ebookmaker write it quoted (`"Cover"`). Shown as a navigation label, the quotes are noise.
 */
private fun String.withoutEnclosingQuotes(): String {
    val inner = when {
        length > 2 && startsWith('"') && endsWith('"') -> substring(1, lastIndex)
        length > 2 && startsWith('“') && endsWith('”') -> substring(1, lastIndex)
        else -> return this
    }
    return inner.takeUnless { it.any { char -> char == '"' || char == '“' || char == '”' } }?.trim() ?: this
}

private fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().buffered().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { byte ->
        (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
    }
}

// Without the file's word for it, a book is set the way most of its readable pages are styled
private fun List<PreparedBookFileDocument>.mostDeclaredWritingMode(readingOrderIds: Set<String>): BookWritingMode? =
    filter { it.hasReadableContent && it.document.resourceId in readingOrderIds }
        .groupingBy { it.document.writingMode }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key
