package tachiyomi.source.local.title

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.ChapterKind
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.SEntryChapterGroup
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toJavaLocalDate
import logcat.LogPriority
import tachiyomi.core.common.storage.ListedStorageFile
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.chapterVolume
import tachiyomi.domain.entry.model.volumeChapterGroups
import tachiyomi.domain.entry.service.ChapterRecognition
import tachiyomi.domain.entry.service.withDeclaredChapterOrder
import tachiyomi.domain.entry.service.withDeclaredReleaseDate
import tachiyomi.domain.storage.service.StorageFolders
import tachiyomi.i18n.*
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.details.LocalTitleDetails
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.io.isChapterFile

private const val UNKNOWN_NUMBER = -1.0
private const val FILES_READ_AT_ONCE = 4

/**
 * Reads the local source's titles of one [type], each a folder in the type's own folder named by the title's URL.
 *
 * A title's chapters are those its `details.json` lists, in that order. Without such a list they are found by name: a
 * chapter straight in the title's folder, and any other folder that holds chapters is a group, such as a season;
 * folders without any, such as one of fonts, are left out.
 */
internal abstract class LocalTitles(
    protected val fileSystem: LocalSourceFileSystem,
    private val coverManager: LocalCoverManager,
    protected val detailsReader: LocalTitleDetailsReader,
    protected val localize: (StringResource) -> String,
) {
    abstract val type: EntryType

    /** A title can have hundreds of chapters, whose files are opened several at once but not all. */
    private val readingDispatcher = Dispatchers.IO.limitedParallelism(FILES_READ_AT_ONCE)

    /** What the chapter at [chapterUrl] opens as; null for an address that isn't of this type. */
    abstract fun getMedia(chapterUrl: String): EntryMedia?

    /** The address of the chapter at [path] in the folder of the title at [titleUrl]. */
    protected open fun chapterUrl(titleUrl: String, path: String): String = "$titleUrl/$path"

    /** Whether [folder] is a chapter itself, rather than a group of them. */
    protected open fun isChapterFolder(folder: StorageFile): Boolean = false

    /** Fills [entry] with what the files in its [directory] say about it, [firstChapter] being where reading starts. */
    protected open fun fillFromFiles(entry: LocalEntryMetadata, directory: StorageFile, firstChapter: StorageFile?) =
        Unit

    /** Fills [chapter] with what its [file] says about it. */
    protected open fun fillFromFile(chapter: LocalEntryChapterMetadata, file: StorageFile) = Unit

    /** The group of the chapters straight in the title's folder that name [season], where they name more than one. */
    protected open fun seasonGroup(season: String): String? = null

    /** The address of a cover taken from the title's [firstChapter], for a title without a cover picture. */
    protected open fun coverInside(titleUrl: String, firstChapter: StorageFile): String? = null

    /**
     * When something in the title's [directory] last changed, as Latest lists it. A folder's own time doesn't change
     * with what is added to the folders inside it.
     */
    fun lastModified(directory: StorageFile): Long = directory.listWithDetails()
        .filter { it.isDirectory }
        .maxOfOrNull { it.lastModified }
        .let { maxOf(it ?: 0L, directory.lastModified()) }

    /** The title at [url] as the list of titles shows it. */
    fun getListed(url: String): LocalEntryMetadata {
        val entry = LocalEntryMetadata(type = type, url = url, title = url)
        val directory = fileSystem.getTitleDirectory(type, url) ?: return entry
        val files = directory.listFiles().orEmpty()
        try {
            val details = detailsReader.read(files)
            entry.thumbnailUrl = coverManager.findCover(directory, files, details)?.uri
                ?: firstChapter(directory, details)?.let { coverInside(url, it) }
            entry.singleChapter = details?.singleChapter == true
        } catch (e: Exception) {
            // The title says what is wrong once opened, and the others are still listed
            logcat(LogPriority.ERROR, e) { "Failed to read the details of $url" }
            entry.thumbnailUrl = coverManager.findCover(directory, files, details = null)?.uri
        }
        return entry
    }

    /** [entry] with what its files say about it. */
    suspend fun getDetails(entry: LocalEntryMetadata): LocalEntryMetadata = withIOContext {
        val directory = fileSystem.getTitleDirectory(type, entry.url) ?: return@withIOContext entry
        val files = directory.listFiles().orEmpty()
        val details = detailsReader.read(files)
        val firstChapter = firstChapter(directory, details)

        entry.title = entry.url
        fillFromFiles(entry, directory, firstChapter)
        details?.applyTo(entry)
        // Nothing else says these, so what the file no longer lists is gone
        entry.alternativeTitles = details?.alternativeTitles.orEmpty()
        entry.singleChapter = details?.singleChapter == true
        entry.memo = entry.memo.withDeclaredChapterOrder(details?.chapters != null)
        val cover = coverManager.findCover(directory, files, details)?.uri
            ?: firstChapter?.let { coverInside(entry.url, it) }
        cover?.let { entry.thumbnailUrl = it }
        coverManager.findBackground(directory, files, details)?.let { entry.backgroundUrl = it.uri }
        entry
    }

    /**
     * The chapters in the title's folder. A folder that isn't there now, as on a removed SD card, fails instead of
     * listing none: a refresh would then remove the title's chapters with everything read in them.
     */
    suspend fun getChapters(entry: LocalEntryMetadata): LocalChapterList = withIOContext {
        val directory = fileSystem.getTitleDirectory(type, entry.url) ?: throw folderMissing(entry.url)
        val files = detailsReader.read(directory)?.chapters?.mapNotNull { listedChapter(directory, it) }
            ?: foundChapters(entry.url, directory)
        // Storage that goes away while it is read lists nothing as well
        if (files.isEmpty() && directory.listFiles() == null) throw folderMissing(entry.url)
        val chapters = files.map { async(readingDispatcher) { readChapter(entry.url, directory, it) } }.awaitAll()
        LocalChapterList(chapters.asReversed().map { it.toSEntryChapter() }, groupsOf(chapters))
    }

    private fun folderMissing(titleUrl: String) = Exception(
        localize(MR.strings.local_title_folder_missing).format("${StorageFolders.localSource(type)}/$titleUrl"),
    )

    private fun readChapter(
        titleUrl: String,
        directory: StorageFile,
        chapterFile: LocalChapterFile,
    ): LocalEntryChapterMetadata {
        val chapter = LocalEntryChapterMetadata(
            url = chapterUrl(titleUrl, chapterFile.path),
            name = chapterFile.name,
            number = chapterFile.number,
            group = chapterFile.group,
            dateUpload = chapterFile.date,
        )
        val listed = chapterFile.listed
        if (listed == null) {
            fillFromFile(chapter, chapterFile.file)
            // The folder it was put in says more than the volume a file names
            chapterFile.group?.let { chapter.group = it }
        } else {
            chapter.summary = listed.summary
            chapter.previewUrl = listed.preview?.ifBlank { null }?.let { detailsReader.findPicture(directory, it) }?.uri
            chapter.kind = if (listed.filler == true) ChapterKind.FILLER else ChapterKind.REGULAR
            listed.date?.let { chapter.memo = chapter.memo.withDeclaredReleaseDate(it.toJavaLocalDate()) }
        }
        return chapter
    }

    private fun groupsOf(chapters: List<LocalEntryChapterMetadata>): List<SEntryChapterGroup> {
        val (volumes, named) = chapters.mapNotNull { it.group }.distinct().partition { chapterVolume(it) != null }
        return named.map { SEntryChapterGroup.create(it, it) } + volumeChapterGroups(volumes)
    }

    /** Where reading the title starts, looking at no more of its files than it takes to find that. */
    private fun firstChapter(directory: StorageFile, details: LocalTitleDetails?): StorageFile? {
        val listed = details?.chapters ?: return foundFiles(directory).firstOrNull()?.file
        return listed.firstNotNullOfOrNull { listedChapterFile(directory, it) }
    }

    /** The file or folder [chapter] lists, null where it is missing. */
    private fun listedChapterFile(directory: StorageFile, chapter: LocalTitleDetails.Chapter): StorageFile? =
        detailsReader.findListed(directory, chapter.file) { isChapter(it, it.isDirectory) }

    private fun listedChapter(directory: StorageFile, chapter: LocalTitleDetails.Chapter): LocalChapterFile? {
        val file = listedChapterFile(directory, chapter) ?: return null
        return LocalChapterFile(
            file = file,
            path = chapter.file,
            name = chapter.name?.ifBlank { null }
                ?: chapterName(chapter.file.substringAfterLast('/'), file.isDirectory),
            listed = chapter,
            number = chapter.number?.content?.ifBlank { null },
            group = chapter.group?.ifBlank { null },
            date = chapter.date?.atStartOfDayIn(TimeZoneContext.System.currentTimeZone())
                ?.toEpochMilliseconds()
                ?: file.lastModified(),
        )
    }

    private fun foundChapters(url: String, directory: StorageFile): List<LocalChapterFile> {
        val files = foundFiles(directory).toList()
        val chapters = files.groupBy(FoundFile::group)
            .flatMap { (group, filesOfGroup) -> numberedChapters(url, group, filesOfGroup) }
            .associateBy(LocalChapterFile::path)
        return files.map { chapters.getValue(it.path) }
    }

    /** The chapters by name, those of a group where the group's name comes. */
    private fun foundFiles(directory: StorageFile): Sequence<FoundFile> =
        directory.sortedChildren().asSequence().flatMap { child ->
            when {
                isChapter(child) -> sequenceOf(FoundFile(child, group = null))
                child.isDirectory ->
                    child.file.sortedChildren().asSequence().filter(::isChapter).map { FoundFile(it, child.name) }
                else -> emptySequence()
            }
        }

    private fun isChapter(listed: ListedStorageFile) = listed.name != null && isChapter(listed.file, listed.isDirectory)

    private fun isChapter(file: StorageFile, isDirectory: Boolean) =
        if (isDirectory) isChapterFolder(file) else isChapterFile(type, file)

    /** The [files] of one [group] as chapters, numbered together since one name alone doesn't always tell. */
    private fun numberedChapters(url: String, group: String?, files: List<FoundFile>): List<LocalChapterFile> {
        val names = files.map { chapterName(it.listed.name.orEmpty(), it.listed.isDirectory) }
        val numberings = ChapterRecognition.parseChapterNumbers(
            url,
            names.asReversed().map { ChapterRecognition.SourceChapter(it, UNKNOWN_NUMBER) },
        ).asReversed()
        val namesSeasons = group == null && numberings.mapNotNullTo(HashSet()) { it.volume }.size > 1
        return files.indices.map { index ->
            val numbering = numberings[index]
            LocalChapterFile(
                file = files[index].file,
                path = files[index].path,
                name = names[index],
                listed = null,
                number = numbering.chapter,
                group = group ?: numbering.volume?.takeIf { namesSeasons }?.let(::seasonGroup),
                date = files[index].listed.lastModified.coerceAtLeast(0L),
            )
        }
    }

    private fun chapterName(fileName: String, isDirectory: Boolean) =
        if (isDirectory) fileName else fileName.substringBeforeLast('.')

    private fun StorageFile.sortedChildren(): List<ListedStorageFile> = listWithDetails()
        .filterNot { it.name.orEmpty().startsWith('.') }
        .sortedWith { a, b -> a.name.orEmpty().compareToCaseInsensitiveNaturalOrder(b.name.orEmpty()) }

    private class FoundFile(val listed: ListedStorageFile, val group: String?) {
        val file get() = listed.file
        val path = listOfNotNull(group, listed.name).joinToString("/")
    }
}
