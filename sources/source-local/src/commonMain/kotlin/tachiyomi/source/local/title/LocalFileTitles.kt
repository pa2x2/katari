package tachiyomi.source.local.title

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.SEntryChapterGroup
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import logcat.LogPriority
import tachiyomi.core.common.storage.ListedStorageFile
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.service.ChapterRecognition
import tachiyomi.domain.entry.service.withDeclaredChapterOrder
import tachiyomi.i18n.*
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.details.LocalTitleDetails
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.io.isChapterFile

/**
 * Titles whose chapters are single files, such as an episode's video. The chapters are those `details.json` lists, in
 * its order. Without such a list they are found by name: a file in the title's folder is a chapter, and a folder of
 * them is a group, such as a season; folders without any, such as one of fonts, are left out.
 */
internal abstract class LocalFileTitles(
    protected val fileSystem: LocalSourceFileSystem,
    private val coverManager: LocalCoverManager,
    private val detailsReader: LocalTitleDetailsReader,
    protected val localize: (StringResource) -> String,
) : LocalTitles {

    /** The address of the chapter at [path] in the folder of the title at [titleUrl]. */
    protected open fun chapterUrl(titleUrl: String, path: String): String = "$titleUrl/$path"

    /** What to call a chapter nothing but its file names. */
    protected open fun nameInside(chapter: LocalChapterFile): String? = null

    /** Fills [entry] with what the title's [first] chapter says about it. */
    protected open fun fillFromChapter(entry: LocalEntryMetadata, first: LocalChapterFile) = Unit

    /** The address of a cover the title's [first] chapter holds, for a title without a cover picture. */
    protected open fun coverInside(titleUrl: String, first: LocalChapterFile): String? = null

    // A folder's own time doesn't change with what is added to the folders inside it
    override fun lastModified(directory: StorageFile): Long = directory.listWithDetails()
        .filter { it.isDirectory }
        .maxOfOrNull { it.lastModified }
        .let { maxOf(it ?: 0L, directory.lastModified()) }

    override fun findCover(url: String): String? = coverManager.find(type, url)?.uri ?: findCoverInside(url)

    /** Null also where `details.json` is wrong: the title says so once opened, and the others are still listed. */
    private fun findCoverInside(url: String): String? = try {
        fileSystem.getTitleDirectory(type, url)
            ?.let { chapterFiles(url, it, detailsReader.read(it)).firstOrNull() }
            ?.let { coverInside(url, it) }
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Failed to find a cover for $url" }
        null
    }

    override suspend fun getDetails(entry: LocalEntryMetadata): LocalEntryMetadata = withIOContext {
        val directory = fileSystem.getTitleDirectory(type, entry.url) ?: return@withIOContext entry
        val details = detailsReader.read(directory)
        val first = chapterFiles(entry.url, directory, details).firstOrNull()

        entry.title = entry.url
        first?.let { fillFromChapter(entry, it) }
        details?.applyTo(entry)
        entry.memo = entry.memo.withDeclaredChapterOrder(details?.chapters != null)
        val cover = coverManager.find(type, entry.url)?.uri ?: first?.let { coverInside(entry.url, it) }
        cover?.let { entry.thumbnailUrl = it }
        entry
    }

    override suspend fun getChapters(entry: LocalEntryMetadata): LocalChapterList = withIOContext {
        val directory = fileSystem.getTitleDirectory(type, entry.url)
        val files = directory?.let { chapterFiles(entry.url, it, detailsReader.read(it)) }.orEmpty().toList()
        LocalChapterList(
            chapters = files.asReversed().map { chapter ->
                LocalEntryChapterMetadata(
                    url = chapterUrl(entry.url, chapter.path),
                    name = chapter.givenName ?: nameInside(chapter) ?: chapter.fileName,
                    number = chapter.number,
                    group = chapter.group,
                    dateUpload = chapter.date,
                ).toSEntryChapter()
            },
            groups = files.mapNotNull(LocalChapterFile::group).distinct().map { SEntryChapterGroup.create(it, it) },
        )
    }

    /** The chapters of the title at [url] in reading order, looking no further than those taken. */
    private fun chapterFiles(
        url: String,
        directory: StorageFile,
        details: LocalTitleDetails?,
    ): Sequence<LocalChapterFile> =
        details?.chapters?.asSequence()?.mapNotNull { listedChapter(directory, it) }
            ?: foundChapters(url, directory)

    /** The file [chapter] lists, null where it is missing. */
    private fun listedChapter(directory: StorageFile, chapter: LocalTitleDetails.Chapter): LocalChapterFile? {
        val file = try {
            fileSystem.findFile(directory, chapter.file)
        } catch (e: IllegalArgumentException) {
            throw wrongFile(chapter, e)
        } ?: return null
        if (file.isDirectory || !isChapterFile(type, file)) throw wrongFile(chapter)
        return LocalChapterFile(
            file = file,
            path = chapter.file,
            givenName = chapter.name?.ifBlank { null } ?: chapter.file.substringAfterLast('/').substringBeforeLast('.'),
            number = chapter.number?.content?.ifBlank { null },
            group = chapter.group?.ifBlank { null },
            date = chapter.date?.atStartOfDayIn(TimeZoneContext.System.currentTimeZone())
                ?.toEpochMilliseconds()
                ?: file.lastModified(),
        )
    }

    private fun wrongFile(chapter: LocalTitleDetails.Chapter, cause: Throwable? = null) =
        Exception(localize(MR.strings.local_details_wrong_file).format(chapter.file), cause)

    /** Files and groups follow each other by name. */
    private fun foundChapters(url: String, directory: StorageFile): Sequence<LocalChapterFile> =
        directory.sortedChildren().asSequence().flatMap { child ->
            if (child.isDirectory) {
                child.file.sortedChildren().asSequence()
                    .filterNot { it.isDirectory }
                    .mapNotNull { foundChapter(url, it, group = child.name) }
            } else {
                listOfNotNull(foundChapter(url, child, group = null)).asSequence()
            }
        }

    private fun foundChapter(url: String, listed: ListedStorageFile, group: String?): LocalChapterFile? {
        val name = listed.name?.takeIf { isChapterFile(type, listed.file) } ?: return null
        return LocalChapterFile(
            file = listed.file,
            path = listOfNotNull(group, name).joinToString("/"),
            givenName = null,
            number = ChapterRecognition.parseChapterNumber(url, name.substringBeforeLast('.')),
            group = group,
            date = listed.lastModified.coerceAtLeast(0L),
        )
    }

    private fun StorageFile.sortedChildren(): List<ListedStorageFile> = listWithDetails()
        .filterNot { it.name.orEmpty().startsWith('.') }
        .sortedWith { a, b -> a.name.orEmpty().compareToCaseInsensitiveNaturalOrder(b.name.orEmpty()) }
}
