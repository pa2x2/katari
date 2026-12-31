package app.katari.entry.interactions.book.format.epub.preparation

import app.katari.entry.interactions.book.document.preparation.bookfile.BookFileFormat
import app.katari.entry.interactions.book.document.preparation.bookfile.BookFileResources
import app.katari.entry.interactions.book.document.preparation.bookfile.OpenedBookFile
import app.katari.entry.interactions.book.document.preparation.bookfile.PreparedBookFileDocument
import app.katari.entry.interactions.book.format.epub.EpubContract
import app.katari.entry.interactions.book.format.epub.archive.EpubArchive
import app.katari.entry.interactions.book.format.epub.navigation.EpubNavigationParser
import app.katari.entry.interactions.book.format.epub.packageinfo.EpubManifestItem
import app.katari.entry.interactions.book.format.epub.packageinfo.EpubPackage
import app.katari.entry.interactions.book.format.epub.packageinfo.EpubPackageParser
import app.katari.entry.interactions.book.format.epub.resource.EpubArchiveResourceLoader
import app.katari.entry.interactions.book.format.html.prosechapter.css.CssViewport
import app.katari.entry.interactions.book.publication.BookNavigationItem
import app.katari.entry.interactions.book.publication.BookResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

internal class EpubBookFormat : BookFileFormat {
    override val id = "epub"
    override val name = "EPUB"
    override val mediaType = EpubContract.FORMAT

    override suspend fun open(file: File): OpenedBookFile {
        val archive = withContext(Dispatchers.IO) { EpubArchive(file) }
        return try {
            OpenedEpub(archive, withContext(Dispatchers.Default) { EpubPackageParser(archive).parse() })
        } catch (error: Throwable) {
            archive.close()
            throw error
        }
    }
}

private class OpenedEpub(
    private val archive: EpubArchive,
    private val packageInfo: EpubPackage,
) : OpenedBookFile {
    private val documentPreparer = EpubDocumentPreparer()

    override val languages = packageInfo.languages
    override val readingDirection = packageInfo.pageProgression
    override val writingMode = packageInfo.primaryWritingMode

    override suspend fun prepareDocuments(
        revision: String,
        resources: BookFileResources,
        viewport: CssViewport,
        onProgress: (Float) -> Unit,
    ): List<PreparedBookFileDocument> = coroutineScope {
        val places = Semaphore(DOCUMENTS_AT_ONCE)
        val conversions = packageInfo.documents.map { item ->
            val own = BookFileResources()
            own to async { places.withPermit { prepareDocument(item, revision, own, viewport) } }
        }
        conversions.mapIndexed { index, (own, conversion) ->
            onProgress(index.toFloat() / conversions.size)
            conversion.await().also { resources.addAll(own) }
        }
    }

    private suspend fun prepareDocument(
        item: EpubManifestItem,
        revision: String,
        resources: BookFileResources,
        viewport: CssViewport,
    ): PreparedBookFileDocument = if (!item.isRemote && documentPreparer.supports(item.mediaType)) {
        documentPreparer.prepare(
            archive,
            packageInfo,
            item,
            revision,
            resources.derived,
            resources.remote,
            viewport,
        )
    } else {
        PreparedBookFileDocument(documentPreparer.unsupported(item.resourceId, revision), title = null)
    }

    override fun readingOrder(documents: List<PreparedBookFileDocument>) = packageInfo.readingOrder.map { item ->
        BookResource(item.resourceId, item.mediaType, title = null)
    }

    override suspend fun navigation(documents: List<PreparedBookFileDocument>): List<BookNavigationItem> =
        withContext(Dispatchers.Default) { EpubNavigationParser(archive).parse(packageInfo) }

    override fun resourceLoader(resources: BookFileResources) =
        EpubArchiveResourceLoader(archive, packageInfo, resources.derived)

    override fun close() = archive.close()
}

// Each holds a whole document and its parsed tree in memory while it is converted
private const val DOCUMENTS_AT_ONCE = 4
