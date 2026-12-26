package tachiyomi.source.local.title

import app.katari.localtitle.chapter.ChapterFinder
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.chapter.chapterAddress
import app.katari.localtitle.chapter.chapterName
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.file.isSystemFile
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.ChapterKind
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.SEntryChapterGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toJavaLocalDate
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.chapterVolume
import tachiyomi.domain.entry.model.volumeChapterGroups
import tachiyomi.domain.entry.service.withDeclaredChapterOrder
import tachiyomi.domain.entry.service.withDeclaredReleaseDate
import tachiyomi.domain.storage.service.StorageFolders
import tachiyomi.i18n.*
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.metadata.copyFromDetails
import tachiyomi.source.local.metadata.copyFromInside
import java.io.File

private const val FILES_READ_AT_ONCE = 4

/**
 * Reads the local source's titles of one [type], each a folder in the type's own folder named by the title's URL.
 *
 * A title's chapters are those its `details.json` lists, in that order, or else those [ChapterFinder] finds by name.
 */
internal abstract class LocalTitles(
    val type: EntryType,
    protected val fileSystem: LocalSourceFileSystem,
    private val coverManager: LocalCoverManager,
    protected val detailsReader: LocalTitleDetailsReader,
    protected val localize: (StringResource) -> String,
) {
    private val chapterFinder = ChapterFinder(type) { season -> localize(MR.strings.season_number).format(season) }

    /** A title can have hundreds of chapters, whose files are opened several at once but not all. */
    private val readingDispatcher = Dispatchers.IO.limitedParallelism(FILES_READ_AT_ONCE)

    /** What the chapter at [chapterUrl] opens as; null for an address that isn't of this type. */
    abstract fun getMedia(chapterUrl: String): EntryMedia?

    /** What the files in a title's [directory] say about it, [firstChapter] being where reading starts. */
    protected open fun titleInside(directory: StorageFile, firstChapter: StorageFile?): LocalTitleDetails? = null

    /** What a chapter's [file] says about it. */
    protected open fun chapterInside(file: StorageFile): ChapterInside? = null

    /** A cover taken from the title's [firstChapter], for a title without a cover picture. */
    protected open fun coverInside(titleUrl: String, firstChapter: StorageFile): File? = null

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
                ?: firstChapter(directory, details)?.let { coverInside(url, it) }?.address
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
        titleInside(directory, firstChapter)?.let(entry::copyFromDetails)
        details?.let(entry::copyFromDetails)
        // Nothing else says these, so what the file no longer lists is gone
        entry.alternativeTitles = details?.alternativeTitles.orEmpty()
        entry.singleChapter = details?.singleChapter == true
        entry.memo = entry.memo.withDeclaredChapterOrder(details?.chapters != null)
        val cover = coverManager.findCover(directory, files, details)?.uri
            ?: firstChapter?.let { coverInside(entry.url, it) }?.address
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

    /** What the folder of the title at [url] holds; null where the folder isn't there now. */
    suspend fun readFolder(url: String): LocalTitleFolder? = withIOContext {
        val directory = fileSystem.getTitleDirectory(type, url) ?: return@withIOContext null
        val details = detailsReader.read(directory)
        val chapters = (
            details?.chapters?.map { it.file }
                ?: chapterFinder.findPaths(StoredTitleFile.of(directory))
            ).toSet()
        // Only a comic's chapter can be a folder
        val pictureFolders = if (type == EntryType.MANGA) chapters else emptySet()
        LocalTitleFolder(filesIn(directory, path = null, pictureFolders), chapters, details)
            // Storage that goes away while it is read lists nothing as well
            .takeUnless { it.files.isEmpty() && directory.listFiles() == null }
    }

    /** The files in [folder], which lies at [path], and those in its folders; the ones in [pictureFolders] as one. */
    private fun filesIn(folder: StorageFile, path: String?, pictureFolders: Set<String>): List<LocalTitleFile> =
        folder.listWithDetails().flatMap { listed ->
            val name = listed.name?.takeUnless(::isSystemFile) ?: return@flatMap emptyList()
            val filePath = if (path == null) name else "$path/$name"
            when {
                !listed.isDirectory ->
                    listOf(LocalTitleFile(listed.file, filePath, false, listed.length, listed.lastModified))
                filePath in pictureFolders -> {
                    val pictures = listed.file.listWithDetails().filterNot { it.isDirectory }
                    val modifiedAt = (pictures + listed).maxOf { it.lastModified }
                    listOf(LocalTitleFile(listed.file, filePath, true, pictures.sumOf { it.length }, modifiedAt))
                }
                else -> filesIn(listed.file, filePath, pictureFolders)
            }
        }

    /** What the files of the title at [url] say about it inside; null where its folder isn't there now. */
    suspend fun readTitleInside(url: String): LocalTitleInside? = withIOContext {
        val directory = fileSystem.getTitleDirectory(type, url) ?: return@withIOContext null
        val files = directory.listFiles().orEmpty()
        val details = detailsReader.read(files)
        val firstChapter = firstChapter(directory, details)
        LocalTitleInside(
            details = titleInside(directory, firstChapter),
            cover = if (coverManager.findCover(directory, files, details) == null) {
                firstChapter?.let { coverInside(url, it) }
            } else {
                null
            },
        )
    }

    /** What the chapter in [file] says about itself inside. */
    suspend fun readChapterInside(file: StorageFile): ChapterInside? = withIOContext { chapterInside(file) }

    private fun folderMissing(titleUrl: String) = Exception(
        localize(MR.strings.local_title_folder_missing).format("${StorageFolders.localSource(type)}/$titleUrl"),
    )

    private fun readChapter(
        titleUrl: String,
        directory: StorageFile,
        chapterFile: LocalChapterFile,
    ): LocalEntryChapterMetadata {
        val chapter = LocalEntryChapterMetadata(
            url = chapterAddress(type, titleUrl, chapterFile.path),
            name = chapterFile.name,
            number = chapterFile.number,
            group = chapterFile.group,
            dateUpload = chapterFile.date,
        )
        val listed = chapterFile.listed
        if (listed == null) {
            chapterInside(chapterFile.file)?.let(chapter::copyFromInside)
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
        val listed = details?.chapters ?: return chapterFinder.findFirst(StoredTitleFile.of(directory))?.listed?.file
        return listed.firstNotNullOfOrNull { listedChapterFile(directory, it) }
    }

    /** The file or folder [chapter] lists, null where it is missing. */
    private fun listedChapterFile(directory: StorageFile, chapter: LocalTitleDetails.Chapter): StorageFile? =
        detailsReader.findListed(directory, chapter.file) { chapterFinder.isChapter(StoredTitleFile.of(it)) }

    private fun listedChapter(directory: StorageFile, chapter: LocalTitleDetails.Chapter): LocalChapterFile? {
        val file = listedChapterFile(directory, chapter) ?: return null
        return LocalChapterFile(
            file = file,
            path = chapter.file,
            name = chapter.name?.ifBlank { null }
                ?: chapterName(chapter.file.substringAfterLast('/'), isFolder = file.isDirectory),
            listed = chapter,
            number = chapter.number?.content?.ifBlank { null },
            group = chapter.group?.ifBlank { null },
            date = chapter.date?.atStartOfDayIn(TimeZoneContext.System.currentTimeZone())
                ?.toEpochMilliseconds()
                ?: file.lastModified(),
        )
    }

    private val File.address get() = toPath().toUri().toString()

    private fun foundChapters(url: String, directory: StorageFile): List<LocalChapterFile> =
        chapterFinder.findAll(url, StoredTitleFile.of(directory)).map { found ->
            LocalChapterFile(
                file = found.file.listed.file,
                path = found.path,
                name = found.name,
                listed = null,
                number = found.number,
                group = found.group,
                date = found.file.listed.lastModified.coerceAtLeast(0L),
            )
        }
}
