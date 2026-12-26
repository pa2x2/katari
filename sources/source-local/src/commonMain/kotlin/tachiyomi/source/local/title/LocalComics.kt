package tachiyomi.source.local.title

import app.katari.core.archive.ArchiveOpener
import app.katari.core.archive.ArchiveReader
import app.katari.core.archive.EpubReader
import app.katari.core.archive.LibarchiveUnavailableException
import app.katari.core.image.decode.isImageFile
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryImagePage
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import logcat.LogPriority
import nl.adaptivity.xmlutil.serialization.XML
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.extension
import tachiyomi.core.common.storage.nameWithoutExtension
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.core.metadata.comicinfo.COMIC_INFO_FILE
import tachiyomi.core.metadata.comicinfo.ComicInfo
import tachiyomi.core.metadata.tachiyomi.MangaDetails
import tachiyomi.domain.entry.model.volumeGroups
import tachiyomi.domain.entry.service.ChapterRecognition
import tachiyomi.i18n.*
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.Archive
import tachiyomi.source.local.io.Format
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.metadata.comicInfoXmlReader
import tachiyomi.source.local.metadata.copyFromComicInfo
import tachiyomi.source.local.metadata.fillMetadata
import tachiyomi.source.local.metadata.getComicInfo
import java.io.InputStream

/**
 * Comics: folders of images, archives and epubs, each a chapter. A `ComicInfo.xml` in a title's folder describes the
 * title, and one in a chapter describes the chapter.
 */
internal class LocalComics(
    private val fileSystem: LocalSourceFileSystem,
    private val coverManager: LocalCoverManager,
    private val archives: ArchiveOpener,
    private val json: Json,
    private val xml: XML,
    private val localize: (StringResource) -> String,
) : LocalTitles {

    override val type = EntryType.MANGA

    override suspend fun getDetails(entry: LocalEntryMetadata): LocalEntryMetadata = withIOContext {
        coverManager.find(type, entry.url)?.let {
            entry.thumbnailUrl = it.uri
        }

        // Augment entry details based on metadata files
        try {
            val mangaDir =
                fileSystem.getTitleDirectory(type, entry.url) ?: error("${entry.url} is not a valid directory")
            val mangaDirFiles = mangaDir.listFiles().orEmpty()

            val comicInfoFile = mangaDirFiles
                .firstOrNull { it.name == COMIC_INFO_FILE }
            val noXmlFile = mangaDirFiles
                .firstOrNull { it.name == ".noxml" }
            val legacyJsonDetailsFile = mangaDirFiles
                .firstOrNull { it.extension == "json" }

            when {
                // Top level ComicInfo.xml
                comicInfoFile != null -> {
                    noXmlFile?.delete()
                    setEntryDetailsFromComicInfoFile(comicInfoFile.openInputStream(), entry)
                }

                // Old custom JSON format
                // TODO: remove support for this entirely after a while
                legacyJsonDetailsFile != null -> {
                    json.decodeFromStream<MangaDetails>(legacyJsonDetailsFile.openInputStream()).run {
                        title?.let { entry.title = it }
                        author?.let { entry.author = it }
                        artist?.let { entry.artist = it }
                        description?.let { entry.description = it }
                        genre?.let { entry.genre = it }
                        status?.let { entry.status = it }
                    }
                    // Replace with ComicInfo.xml file
                    val comicInfo = entry.getComicInfo()
                    mangaDir
                        .createFile(COMIC_INFO_FILE)
                        ?.openOutputStream()
                        ?.use {
                            val comicInfoString = xml.encodeToString(ComicInfo.serializer(), comicInfo)
                            it.write(comicInfoString.toByteArray())
                            legacyJsonDetailsFile.delete()
                        }
                }

                // Copy ComicInfo.xml from chapter archive to top level if found
                noXmlFile == null -> {
                    val chapterArchives = mangaDirFiles.filter(Archive::isSupported)

                    val copiedFile = copyComicInfoFileFromChapters(chapterArchives, mangaDir)
                    if (copiedFile != null) {
                        setEntryDetailsFromComicInfoFile(copiedFile.openInputStream(), entry)
                    } else {
                        // Avoid re-scanning
                        mangaDir.createFile(".noxml")
                    }
                }
            }
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Error setting entry details from local metadata for ${entry.title}" }
        }

        return@withIOContext entry
    }

    private fun <T> getComicInfoForChapter(chapter: StorageFile, block: (InputStream) -> T): T? {
        return if (chapter.isDirectory) {
            chapter.findFile(COMIC_INFO_FILE)?.openInputStream()?.use(block)
        } else {
            openArchive(chapter).use { reader ->
                reader.getInputStream(COMIC_INFO_FILE)?.use(block)
            }
        }
    }

    private fun copyComicInfoFileFromChapters(chapterArchives: List<StorageFile>, folder: StorageFile): StorageFile? {
        for (chapter in chapterArchives) {
            val file = getComicInfoForChapter(chapter) f@{ stream ->
                return@f copyComicInfoFile(stream, folder)
            }
            if (file != null) return file
        }
        return null
    }

    private fun copyComicInfoFile(comicInfoFileStream: InputStream, folder: StorageFile): StorageFile? {
        return folder.createFile(COMIC_INFO_FILE)?.apply {
            openOutputStream().use { outputStream ->
                comicInfoFileStream.use { it.copyTo(outputStream) }
            }
        }
    }

    private fun parseComicInfo(stream: InputStream): ComicInfo {
        return comicInfoXmlReader(stream).use {
            xml.decodeFromReader<ComicInfo>(it)
        }
    }

    private fun setEntryDetailsFromComicInfoFile(stream: InputStream, entry: LocalEntryMetadata) {
        entry.copyFromComicInfo(parseComicInfo(stream))
    }

    private fun setChapterDetailsFromComicInfoFile(stream: InputStream, chapter: LocalEntryChapterMetadata) {
        chapter.copyFromComicInfo(parseComicInfo(stream))
    }

    override suspend fun getChapters(entry: LocalEntryMetadata): LocalChapterList = withIOContext {
        val chapters = fileSystem.getTitleFiles(type, entry.url)
            .filterNot { it.name.orEmpty().startsWith('.') }
            .filter(Format::isSupported)
            .map { chapterFile ->
                LocalEntryChapterMetadata(
                    url = "${entry.url}/${chapterFile.name}",
                    name = if (chapterFile.isDirectory) {
                        chapterFile.name
                    } else {
                        chapterFile.nameWithoutExtension
                    }.orEmpty(),
                    dateUpload = chapterFile.lastModified(),
                ).apply {
                    number = ChapterRecognition.parseChapterNumber(entry.title, name)

                    try {
                        val format = Format.valueOf(chapterFile)
                        if (format is Format.Epub) {
                            openEpub(format.file).use { epub ->
                                epub.fillMetadata(entry, this)
                            }
                        } else {
                            val _ = getComicInfoForChapter(chapterFile) { stream ->
                                setChapterDetailsFromComicInfoFile(stream, this)
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Failed to read metadata for ${chapterFile.name}" }
                    }
                }
            }
            .sortedWith { c1, c2 ->
                c2.name.compareToCaseInsensitiveNaturalOrder(c1.name)
            }

        // Copy the cover from the first chapter found if not available
        if (entry.thumbnailUrl.isNullOrBlank()) {
            val _ = chapters.lastOrNull()?.let { chapter ->
                updateCover(chapter, entry)
            }
        }

        val listed = chapters.map { it.toSEntryChapter() }
        LocalChapterList(listed, listed.volumeGroups())
    }

    fun getFormat(chapterUrl: String): Format {
        try {
            val (mangaDirName, chapterName) = chapterUrl.split('/', limit = 2)
            return fileSystem.getTitleDirectory(type, mangaDirName)
                ?.findFile(chapterName)
                ?.let(Format.Companion::valueOf)
                ?: throw Exception(localize(MR.strings.chapter_not_found))
        } catch (e: Format.UnknownFormatException) {
            throw Exception(localize(MR.strings.local_invalid_format))
        } catch (e: Exception) {
            throw e
        }
    }

    fun getImagePages(chapterUrl: String): List<EntryImagePage> {
        return when (val format = getFormat(chapterUrl)) {
            is Format.Directory -> {
                format.file.listFiles()
                    .orEmpty()
                    .sortedWith { f1, f2 ->
                        f1.name.orEmpty().compareToCaseInsensitiveNaturalOrder(f2.name.orEmpty())
                    }
                    .filter { !it.isDirectory && isImageFile(it.name) { it.openInputStream() } }
                    .mapIndexed { index, file -> EntryImagePage(index, file.uri, file.uri) }
            }
            is Format.Archive -> {
                openArchive(format.file).use { reader ->
                    reader.useEntries { entries ->
                        entries
                            .sortedWith { f1, f2 -> f1.name.compareToCaseInsensitiveNaturalOrder(f2.name) }
                            .filter { it.isFile && isImageFile(it.name) { reader.getInputStream(it.name)!! } }
                            .mapIndexed { index, entry -> EntryImagePage(index, entry.name) }
                            .toList()
                    }
                }
            }
            is Format.Epub -> {
                openEpub(format.file).use { epub ->
                    epub.getImagesFromPages()
                        .mapIndexed { index, image -> EntryImagePage(index, image) }
                }
            }
        }
    }

    private fun updateCover(chapter: LocalEntryChapterMetadata, entry: LocalEntryMetadata): StorageFile? {
        return try {
            when (val format = getFormat(chapter.url)) {
                is Format.Directory -> {
                    val imageFile = format.file.listFiles()
                        ?.sortedWith { f1, f2 ->
                            f1.name.orEmpty().compareToCaseInsensitiveNaturalOrder(
                                f2.name.orEmpty(),
                            )
                        }
                        ?.find {
                            !it.isDirectory && isImageFile(it.name) { it.openInputStream() }
                        }

                    imageFile?.let { coverManager.update(entry, it.openInputStream()) }
                }
                is Format.Archive -> {
                    openArchive(format.file).use { reader ->
                        val imageFile = reader.useEntries { entries ->
                            entries
                                .sortedWith { f1, f2 -> f1.name.compareToCaseInsensitiveNaturalOrder(f2.name) }
                                .find { it.isFile && isImageFile(it.name) { reader.getInputStream(it.name)!! } }
                        }

                        imageFile?.let { coverManager.update(entry, reader.getInputStream(it.name)!!) }
                    }
                }
                is Format.Epub -> {
                    openEpub(format.file).use { epub ->
                        val imageFile = epub.getImagesFromPages().firstOrNull()

                        imageFile?.let { coverManager.update(entry, epub.getInputStream(it)!!) }
                    }
                }
            }
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Error updating cover for ${entry.title}" }
            null
        }
    }

    private fun openEpub(file: StorageFile): EpubReader = EpubReader(openArchive(file))

    private fun openArchive(file: StorageFile): ArchiveReader {
        return try {
            archives.open(file)
        } catch (e: LibarchiveUnavailableException) {
            throw Exception(localize(MR.strings.local_archive_library_missing), e)
        }
    }
}
