package app.katari.entry.interactions.book.format.epub.preparation

import app.katari.entry.interactions.book.document.preparation.bookfile.BookFileFormat
import app.katari.entry.interactions.book.document.preparation.bookfile.BookFileResources
import app.katari.entry.interactions.book.document.preparation.bookfile.OpenedBookFile
import app.katari.entry.interactions.book.document.preparation.bookfile.PreparedBookFileDocument
import app.katari.entry.interactions.book.document.preparation.bookfile.convertDocuments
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
    ): List<PreparedBookFileDocument> = packageInfo.documents.convertDocuments(onProgress) { item ->
        val own = BookFileResources()
        prepareDocument(item, revision, own, viewport) to own
    }.map { (document, own) ->
        resources.addAll(own)
        document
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
