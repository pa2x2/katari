package tachiyomi.source.local.title

import app.katari.core.archive.LibarchiveUnavailableException
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.system.logcat
import tachiyomi.core.metadata.comicinfo.COMIC_INFO_FILE
import tachiyomi.i18n.*
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.comic.ComicInfoReader
import tachiyomi.source.local.comic.LocalComicFile
import tachiyomi.source.local.comic.LocalComicFolder
import tachiyomi.source.local.comic.LocalComicOpener
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalChapterCovers
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.Format
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.metadata.copyFromComicInfo

/**
 * Comics: folders of images, archives and epubs, each a chapter. A `ComicInfo.xml` in a title's folder describes the
 * title, or else its first chapter does; one in a chapter describes the chapter.
 */
internal class LocalComics(
    fileSystem: LocalSourceFileSystem,
    coverManager: LocalCoverManager,
    detailsReader: LocalTitleDetailsReader,
    localize: (StringResource) -> String,
    private val chapterCovers: LocalChapterCovers,
    private val comics: LocalComicOpener,
    private val comicInfo: ComicInfoReader,
) : LocalTitles(fileSystem, coverManager, detailsReader, localize) {

    override val type = EntryType.MANGA

    override fun isChapterFolder(folder: StorageFile): Boolean = LocalComicFolder.holdsPictures(folder)

    override fun fillFromFiles(entry: LocalEntryMetadata, directory: StorageFile, firstChapter: StorageFile?) {
        val titleInfo = directory.findFile(COMIC_INFO_FILE)
        if (titleInfo != null) {
            val _ = readOrNull(titleInfo) { entry.copyFromComicInfo(comicInfo.read(it.openInputStream())) }
        } else if (firstChapter != null) {
            val _ = readComic(firstChapter) { it.fillMetadata(entry) }
        }
    }

    override fun fillFromFile(chapter: LocalEntryChapterMetadata, file: StorageFile) {
        val _ = readComic(file) { it.fillMetadata(chapter) }
    }

    override fun coverInside(titleUrl: String, firstChapter: StorageFile): String? =
        chapterCovers.get(type, titleUrl, firstChapter) { readComic(firstChapter, LocalComicFile::cover) }

    override fun getMedia(chapterUrl: String): EntryMedia {
        val pages = try {
            comics.open(getFormat(chapterUrl)).use(LocalComicFile::pages)
        } catch (e: LibarchiveUnavailableException) {
            throw Exception(localize(MR.strings.local_archive_library_missing), e)
        }
        return EntryMedia.ImagePages(pages)
    }

    fun getFormat(chapterUrl: String): Format {
        val file = fileSystem.getTitleDirectory(type, chapterUrl.substringBefore('/'))
            ?.let { fileSystem.findFile(it, chapterUrl.substringAfter('/')) }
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
