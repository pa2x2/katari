package tachiyomi.source.local.title

import app.katari.core.archive.LibarchiveUnavailableException
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.chapter.chapterPlace
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.inside.comic.ComicInfoReader
import app.katari.localtitle.inside.comic.LocalComicFile
import app.katari.localtitle.inside.comic.titleInside
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.openInputStream
import tachiyomi.core.common.util.system.logcat
import tachiyomi.core.metadata.comicinfo.COMIC_INFO_FILE
import tachiyomi.i18n.*
import tachiyomi.source.local.comic.LocalComicOpener
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalChapterCovers
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.Format
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.ServerTitles
import java.io.File

/**
 * Comics: folders of images, archives and epubs, each a chapter. A `ComicInfo.xml` in a title's folder describes the
 * title, or else its first chapter does; one in a chapter describes the chapter.
 */
internal class LocalComics(
    fileSystem: LocalSourceFileSystem,
    server: ServerTitles,
    coverManager: LocalCoverManager,
    detailsReader: LocalTitleDetailsReader,
    localize: (StringResource) -> String,
    private val chapterCovers: LocalChapterCovers,
    private val comics: LocalComicOpener,
) : LocalTitles(EntryType.MANGA, fileSystem, server, coverManager, detailsReader, localize) {

    override fun titleInside(title: LocalTitle, firstChapter: StorageFile?): LocalTitleDetails? {
        val titleInfo = title.filesHere.find { it.name == COMIC_INFO_FILE }
            ?: return firstChapter?.let { readComic(it, LocalComicFile::titleInside) }
        return readOrNull(titleInfo) { ComicInfoReader.read(it.openInputStream()).titleInside() }
    }

    override fun chapterInside(file: StorageFile): ChapterInside? = readComic(file, LocalComicFile::chapterInside)

    override fun coverInside(titleUrl: String, firstChapter: StorageFile): File? =
        chapterCovers.get(type, titleUrl, firstChapter) { readComic(firstChapter, LocalComicFile::cover) }

    override suspend fun getMedia(chapterUrl: String): EntryMedia {
        val pages = try {
            comics.open(getFormat(chapterUrl)).use(LocalComicFile::pages)
        } catch (e: LibarchiveUnavailableException) {
            throw Exception(localize(MR.strings.local_archive_library_missing), e)
        }
        return EntryMedia.ImagePages(pages)
    }

    fun getFormat(chapterUrl: String): Format {
        val file = chapterPlace(type, chapterUrl)
            ?.let { findChapterHere(it.titleFolder, it.path) }
            ?: throw Exception(localize(MR.strings.chapter_not_found))
        return try {
            Format.valueOf(file)
        } catch (e: Format.UnknownFormatException) {
            throw Exception(localize(MR.strings.local_invalid_format), e)
        }
    }

    private fun <T> readComic(file: StorageFile, read: (LocalComicFile) -> T): T? =
        readOrNull(file) { comics.open(Format.valueOf(it)).use(read) }

    /** Null where [file] can't be read, which the reader tells once the chapter is opened. */
    private fun <T> readOrNull(file: StorageFile, read: (StorageFile) -> T): T? = try {
        read(file)
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Failed to read ${file.name}" }
        null
    }
}
