package tachiyomi.source.local.title

import app.katari.core.common.chapter.chapterVolume
import app.katari.localtitle.LocalTitleKey
import app.katari.localtitle.chapter.ChapterFinder
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.chapter.ChapterPlace
import app.katari.localtitle.chapter.FoundChapter
import app.katari.localtitle.chapter.chapterAddress
import app.katari.localtitle.chapter.chapterName
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.file.isSystemFile
import app.katari.localtitle.file.titlesFolder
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
import tachiyomi.domain.entry.model.volumeChapterGroups
import tachiyomi.domain.entry.service.withDeclaredChapterOrder
import tachiyomi.domain.entry.service.withDeclaredReleaseDate
import tachiyomi.i18n.*
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.download.TitleFilesByChapter
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.metadata.copyFromDetails
import tachiyomi.source.local.metadata.copyFromInside
import tachiyomi.source.local.server.ServerTitleFile
import tachiyomi.source.local.server.ServerTitles
import java.io.File

private const val FILES_READ_AT_ONCE = 4

/**
 * Reads the local source's titles of one [type], each a folder in the type's own folder named by the title's URL, or one
 * on the [server], whose files are listed like those here.
 *
 * A title's chapters are those [ChapterFinder] finds, by what its `details.json` lists and the names of its files.
 */
internal abstract class LocalTitles(
    val type: EntryType,
    private val fileSystem: LocalSourceFileSystem,
    private val server: ServerTitles,
    private val coverManager: LocalCoverManager,
    protected val detailsReader: LocalTitleDetailsReader,
    protected val localize: (StringResource) -> String,
) {
    private val chapterFinder = ChapterFinder(type) { season -> localize(MR.strings.season_number).format(season) }

    /** A title can have hundreds of chapters, whose files are opened several at once but not all. */
    private val readingDispatcher = Dispatchers.IO.limitedParallelism(FILES_READ_AT_ONCE)

    /** What the chapter at [chapterUrl] opens as; null for an address that isn't of this type. */
    abstract suspend fun getMedia(chapterUrl: String): EntryMedia?

    /** What the [title]'s files here say about it, [firstChapter] being where reading starts, null if it isn't here. */
    protected open fun titleInside(title: LocalTitle, firstChapter: StorageFile?): LocalTitleDetails? = null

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
    suspend fun getListed(url: String): LocalEntryMetadata {
        val entry = LocalEntryMetadata(type = type, url = url, title = url)
        val title = find(url)
        try {
            val details = detailsReader.read(title)
            entry.thumbnailUrl = coverOf(title, url, details, firstChapter = { firstChapter(title, details) })
            entry.singleChapter = details?.singleChapter == true
        } catch (e: Exception) {
            // The title says what is wrong once opened, and the others are still listed
            logcat(LogPriority.ERROR, e) { "Failed to read the details of $url" }
            entry.thumbnailUrl = coverManager.findCover(title, details = null)?.let(title::address)
        }
        return entry
    }

    /** The title [stored] with what its files say about it now. */
    suspend fun getDetails(stored: LocalEntryMetadata): LocalEntryMetadata = withIOContext {
        val title = find(stored.url)
        if (title.isNowhere) return@withIOContext stored
        val details = detailsReader.read(title)
        val firstChapter = firstChapter(title, details)

        // Nothing but the files describes the title, so what they no longer say is gone
        val entry = LocalEntryMetadata(
            type = type,
            url = stored.url,
            title = stored.url,
            updateStrategy = stored.updateStrategy,
            initialized = stored.initialized,
            memo = stored.memo.withDeclaredChapterOrder(details?.chapters != null),
        )
        (titleInside(title, firstChapter?.stored?.file) ?: title.server?.inside)?.let(entry::copyFromDetails)
        details?.let(entry::copyFromDetails)
        entry.alternativeTitles = details?.alternativeTitles.orEmpty()
        entry.singleChapter = details?.singleChapter == true
        entry.thumbnailUrl = coverOf(title, entry.url, details) { firstChapter }
        entry.backgroundUrl = coverManager.findBackground(title, details)?.let(title::address)
        entry
    }

    /** Where the cover of [title] is loaded from: a picture of its own or else the one in its first chapter. */
    private fun coverOf(
        title: LocalTitle,
        url: String,
        details: LocalTitleDetails?,
        firstChapter: () -> PlacedTitleFile?,
    ): String? = coverManager.findCover(title, details)?.let(title::address)
        ?: firstChapter()?.stored?.let { coverInside(url, it.file) }?.address
        ?: title.server?.cover

    /**
     * The chapters in the title's folder and on the server. A folder that isn't there now, as on a removed SD card,
     * fails instead of listing none: a refresh would then remove the title's chapters with everything read in them.
     */
    suspend fun getChapters(entry: LocalEntryMetadata): LocalChapterList = withIOContext {
        val title = find(entry.url)
        if (title.directory == null && title.server?.lacksFilesOfHere != false) throw folderMissing(entry.url)
        val files = chapterFinder.findAll(
            entry.url,
            title.folder,
            detailsReader.read(title),
            listed = { listedChapter(title, it) },
            found = { foundChapter(title, it) },
        ).filterNotNull()
        // Storage that goes away while it is read lists nothing as well
        if (title.directory != null && title.directory.listFiles() == null) throw folderMissing(entry.url)
        val chapters = files.map { async(readingDispatcher) { readChapter(entry.url, title, it) } }.awaitAll()
        LocalChapterList(chapters.asReversed().map { it.toSEntryChapter() }, groupsOf(chapters))
    }

    protected suspend fun find(url: String): LocalTitle =
        LocalTitle(fileSystem.getTitleDirectory(type, url), server.find(LocalTitleKey(type, url)))

    /** The title at [url] by its files here alone; null where its folder isn't there now. */
    private fun findHere(url: String): LocalTitle? =
        fileSystem.getTitleDirectory(type, url)?.let { LocalTitle(it, server = null) }

    /** The file of the chapter at [path] in the title at [url]; null where it isn't here. */
    protected fun findChapterHere(url: String, path: String): StorageFile? =
        fileSystem.getTitleDirectory(type, url)?.let { fileSystem.findFile(it, path) }

    /** What the folder of the title at [url] holds; null where the folder isn't there now. */
    suspend fun readFolder(url: String): LocalTitleFolder? = withIOContext {
        val title = findHere(url) ?: return@withIOContext null
        val directory = checkNotNull(title.directory)
        val details = detailsReader.read(title)
        val chapters = chapterFinder.chapterPaths(title.folder, details).toSet()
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
            if (listed.isDirectory && filePath !in pictureFolders) {
                filesIn(listed.file, filePath, pictureFolders)
            } else {
                listOf(LocalTitleFile.of(listed, filePath, isPictureFolder = listed.isDirectory))
            }
        }

    /** What the files of the title at [url] say about it inside; null where its folder isn't there now. */
    suspend fun readTitleInside(url: String): LocalTitleInside? = withIOContext {
        val title = findHere(url) ?: return@withIOContext null
        val details = detailsReader.read(title)
        val firstChapter = firstChapter(title, details)?.stored?.file
        LocalTitleInside(
            details = titleInside(title, firstChapter),
            cover = if (coverManager.findCover(title, details) == null) {
                firstChapter?.let { coverInside(url, it) }
            } else {
                null
            },
        )
    }

    /** Whether the file of the chapter at [place] isn't here, though the server has it. */
    suspend fun isMissing(place: ChapterPlace): Boolean = withIOContext {
        findChapterHere(place.titleFolder, place.path) == null &&
            server.find(LocalTitleKey(type, place.titleFolder))?.get(place.path) != null
    }

    /** What the server has of the title at [url], by the chapters that need it; null where it has nothing of it. */
    suspend fun filesByChapter(url: String): TitleFilesByChapter? = withIOContext {
        val title = find(url)
        val onServer = title.server ?: return@withIOContext null
        val details = detailsReader.read(title)
        val chapters = chapterFinder.chapterPaths(title.folder, details).toSet()
        val companions = chapters.associateWith { path ->
            companionsOf(path, details?.chapters?.find { it.file == path }, onServer.files)
        }
        TitleFilesByChapter(LocalTitleKey(type, url), title, onServer, companions)
    }

    /** Whether the title at [url] or a chapter of it is shown with the picture at [path], which the server has. */
    suspend fun isShown(url: String, path: String): Boolean = withIOContext {
        val title = find(url)
        val details = detailsReader.read(title)
        coverManager.findCover(title, details)?.serverPath == path ||
            coverManager.findBackground(title, details)?.serverPath == path ||
            details?.chapters.orEmpty().any { it.preview == path }
    }

    /** Those [files] that go with the chapter at [path] alone, [listed] being what `details.json` says of it. */
    protected open fun companionsOf(
        path: String,
        listed: LocalTitleDetails.Chapter?,
        files: List<ServerTitleFile>,
    ): Set<String> = setOfNotNull(listed?.preview?.ifBlank { null })

    /** What the chapter in [file] says about itself inside. */
    suspend fun readChapterInside(file: StorageFile): ChapterInside? = withIOContext { chapterInside(file) }

    private fun folderMissing(titleUrl: String) = Exception(
        localize(MR.strings.local_title_folder_missing).format("${type.titlesFolder}/$titleUrl"),
    )

    private fun readChapter(
        titleUrl: String,
        title: LocalTitle,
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
            insideOf(title, chapterFile.file)?.let(chapter::copyFromInside)
            // The folder it was put in says more than the volume a file names
            chapterFile.group?.let { chapter.group = it }
        } else {
            // Only a comic's file names these, and `details.json` has no fields for them
            val inside = if (type == EntryType.MANGA) insideOf(title, chapterFile.file) else null
            chapter.scanlators = inside?.scanlators.orEmpty()
            chapter.language = inside?.language
            chapter.summary = listed.summary
            chapter.previewUrl = listed.preview?.ifBlank { null }
                ?.let { detailsReader.findPicture(title, it) }
                ?.let(title::address)
            chapter.kind = if (listed.filler == true) ChapterKind.FILLER else ChapterKind.REGULAR
            listed.date?.let { chapter.memo = chapter.memo.withDeclaredReleaseDate(it.toJavaLocalDate()) }
        }
        return chapter
    }

    private fun insideOf(title: LocalTitle, chapter: PlacedTitleFile): ChapterInside? {
        val here = chapter.stored?.file ?: return title.onServer(chapter)?.inside
        return chapterInside(here)
    }

    private fun groupsOf(chapters: List<LocalEntryChapterMetadata>): List<SEntryChapterGroup> {
        val (volumes, named) = chapters.mapNotNull { it.group }.distinct().partition { chapterVolume(it) != null }
        return named.map { SEntryChapterGroup.create(it, it) } + volumeChapterGroups(volumes)
    }

    /** Where reading the title starts, looking at no more of its files than it takes to find that. */
    private fun firstChapter(title: LocalTitle, details: LocalTitleDetails?): PlacedTitleFile? =
        chapterFinder.chapterPaths(title.folder, details).firstNotNullOfOrNull { chapterFile(title, it) }

    /** The chapter's file or folder at [path], null where it is missing. */
    private fun chapterFile(title: LocalTitle, path: String): PlacedTitleFile? =
        detailsReader.findListed(title, path, chapterFinder::isChapter)

    private fun listedChapter(title: LocalTitle, chapter: LocalTitleDetails.Chapter): LocalChapterFile? {
        val file = chapterFile(title, chapter.file) ?: return null
        return LocalChapterFile(
            file = file,
            path = chapter.file,
            name = chapter.name?.ifBlank { null } ?: chapterName(chapter.file.substringAfterLast('/'), file.isFolder),
            listed = chapter,
            number = chapter.number?.content?.ifBlank { null },
            group = chapter.group?.ifBlank { null },
            date = chapter.date?.atStartOfDayIn(TimeZoneContext.System.currentTimeZone())
                ?.toEpochMilliseconds()
                ?: title.modifiedAt(file),
        )
    }

    private val File.address get() = toPath().toUri().toString()

    private fun foundChapter(title: LocalTitle, found: FoundChapter<PlacedTitleFile>) = LocalChapterFile(
        file = found.file,
        path = found.path,
        name = found.name,
        listed = null,
        number = found.number,
        group = found.group,
        date = title.modifiedAt(found.file),
    )
}
