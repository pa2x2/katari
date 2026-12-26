package tachiyomi.source.local.title

import app.katari.book.api.BookCatalogCoverage
import app.katari.book.api.BookContentDescriptor
import app.katari.book.api.BookResourceAvailability
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.BookResourceCatalog
import eu.kanade.tachiyomi.source.entry.BookResourceLocation
import eu.kanade.tachiyomi.source.entry.BookSourceResource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.book.LocalBookFile
import tachiyomi.source.local.book.LocalBookFormat
import tachiyomi.source.local.book.LocalBookOpener
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalChapterCovers
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem

/** Tells a book chapter's address from a comic's, which is only its title's folder and its file. */
private const val CHAPTER_URL_PREFIX = "localbooks/"

/** Books: each file is a chapter, read whole by the book reader. */
internal class LocalBooks(
    fileSystem: LocalSourceFileSystem,
    coverManager: LocalCoverManager,
    detailsReader: LocalTitleDetailsReader,
    localize: (StringResource) -> String,
    private val chapterCovers: LocalChapterCovers,
    private val books: LocalBookOpener,
) : LocalTitles(fileSystem, coverManager, detailsReader, localize) {

    override val type = EntryType.BOOK

    override fun chapterUrl(titleUrl: String, path: String) = CHAPTER_URL_PREFIX + super.chapterUrl(titleUrl, path)

    override fun fillFromFiles(entry: LocalEntryMetadata, directory: StorageFile, firstChapter: StorageFile?) {
        if (firstChapter == null) return
        val _ = readBook(firstChapter) { it.fillMetadata(entry) }
    }

    override fun fillFromFile(chapter: LocalEntryChapterMetadata, file: StorageFile) {
        readBook(file, LocalBookFile::title)?.let { chapter.name = it }
    }

    override fun coverInside(titleUrl: String, firstChapter: StorageFile): String? =
        chapterCovers.get(type, titleUrl, firstChapter) { readBook(firstChapter, LocalBookFile::cover) }

    override fun getMedia(chapterUrl: String): EntryMedia? {
        val path = chapterUrl.removePrefix(CHAPTER_URL_PREFIX)
        if (path == chapterUrl || '/' !in path) return null

        val file = fileSystem.getTitleDirectory(type, path.substringBefore('/'))
            ?.let { fileSystem.findFile(it, path.substringAfter('/')) }
            ?: throw Exception(localize(MR.strings.chapter_not_found))
        val mediaType = LocalBookFormat.of(file)?.mediaType ?: return null
        return EntryMedia.Book(
            descriptor = BookContentDescriptor(mediaType),
            catalog = BookResourceCatalog(
                resources = listOf(
                    BookSourceResource(
                        // The saved place is kept under this, and follows a chapter whose address changes
                        id = chapterUrl,
                        mediaType = mediaType,
                        revision = "${file.length()}-${file.lastModified()}",
                        availability = BookResourceAvailability.AVAILABLE,
                        location = BookResourceLocation.LocalUri(file.uri),
                    ),
                ),
                coverage = BookCatalogCoverage.COMPLETE,
            ),
            initialResourceId = chapterUrl,
        )
    }

    /** Null where the file can't be read, which the reader tells once the book is opened. */
    private fun <T> readBook(file: StorageFile, read: (LocalBookFile) -> T): T? = try {
        LocalBookFormat.of(file)?.let { books.open(file, it).use(read) }
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Failed to read ${file.name}" }
        null
    }
}
