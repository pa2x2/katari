package tachiyomi.source.local.title

import app.katari.book.api.BookCatalogCoverage
import app.katari.book.api.BookContentDescriptor
import app.katari.book.api.BookResourceAvailability
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.chapter.chapterPlace
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.file.BookFormat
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
import tachiyomi.source.local.book.LocalBookFile
import tachiyomi.source.local.book.LocalBookOpener
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalChapterCovers
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.ServerTitles
import java.io.File

/** Books: each file is a chapter, read whole by the book reader. */
internal class LocalBooks(
    fileSystem: LocalSourceFileSystem,
    server: ServerTitles,
    coverManager: LocalCoverManager,
    detailsReader: LocalTitleDetailsReader,
    localize: (StringResource) -> String,
    private val chapterCovers: LocalChapterCovers,
    private val books: LocalBookOpener,
) : LocalTitles(EntryType.BOOK, fileSystem, server, coverManager, detailsReader, localize) {

    override fun titleInside(title: LocalTitle, firstChapter: StorageFile?): LocalTitleDetails? =
        firstChapter?.let { readBook(it, LocalBookFile::titleInside) }

    override fun chapterInside(file: StorageFile): ChapterInside? =
        readBook(file, LocalBookFile::title)?.let { ChapterInside(name = it) }

    override fun coverInside(titleUrl: String, firstChapter: StorageFile): File? =
        chapterCovers.get(type, titleUrl, firstChapter) { readBook(firstChapter, LocalBookFile::cover) }

    override suspend fun getMedia(chapterUrl: String): EntryMedia? {
        val place = chapterPlace(type, chapterUrl) ?: return null
        val file = findChapterHere(place.titleFolder, place.path)
            ?: throw Exception(localize(MR.strings.chapter_not_found))
        val mediaType = BookFormat.of(file.name.orEmpty())?.mediaType ?: return null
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
        BookFormat.of(file.name.orEmpty())?.let { books.open(file, it).use(read) }
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Failed to read ${file.name}" }
        null
    }
}
