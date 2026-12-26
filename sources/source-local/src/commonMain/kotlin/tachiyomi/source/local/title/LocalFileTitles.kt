package tachiyomi.source.local.title

import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.SEntryChapterGroup
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
import tachiyomi.core.common.storage.ListedStorageFile
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.service.ChapterRecognition
import tachiyomi.source.local.LocalEntryChapterMetadata
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.io.isChapterFile

/**
 * Titles of a [type] whose chapters are single files, such as an episode's video. A folder of them in the title's folder
 * is a group of its chapters, such as a season; folders without any, such as one of fonts, are left out.
 */
internal class LocalFileTitles(
    override val type: EntryType,
    private val fileSystem: LocalSourceFileSystem,
    private val coverManager: LocalCoverManager,
) : LocalTitles {

    // A folder's own time doesn't change with what is added to the folders inside it
    override fun lastModified(directory: StorageFile): Long = directory.listWithDetails()
        .filter { it.isDirectory }
        .maxOfOrNull { it.lastModified }
        .let { maxOf(it ?: 0L, directory.lastModified()) }

    override suspend fun getDetails(entry: LocalEntryMetadata): LocalEntryMetadata = withIOContext {
        coverManager.find(type, entry.url)?.let { entry.thumbnailUrl = it.uri }
        entry
    }

    override suspend fun getChapters(entry: LocalEntryMetadata): LocalChapterList = withIOContext {
        val files = fileSystem.getTitleDirectory(type, entry.url)?.let(::chapterFiles).orEmpty()
        LocalChapterList(
            chapters = files.asReversed().map { chapter ->
                val name = chapter.name.substringBeforeLast('.')
                LocalEntryChapterMetadata(
                    url = listOfNotNull(entry.url, chapter.group, chapter.name).joinToString("/"),
                    name = name,
                    number = ChapterRecognition.parseChapterNumber(entry.title, name),
                    group = chapter.group,
                    dateUpload = chapter.lastModified,
                ).toSEntryChapter()
            },
            groups = files.mapNotNull(ChapterFile::group).distinct().map { SEntryChapterGroup.create(it, it) },
        )
    }

    /** The title's chapters in reading order: files and groups follow each other by name. */
    private fun chapterFiles(directory: StorageFile): List<ChapterFile> = directory.sortedChildren()
        .flatMap { child ->
            if (child.isDirectory) {
                child.file.sortedChildren().filterNot { it.isDirectory }.mapNotNull { chapterFile(it, child.name) }
            } else {
                listOfNotNull(chapterFile(child, group = null))
            }
        }

    private fun chapterFile(listed: ListedStorageFile, group: String?): ChapterFile? {
        val name = listed.name?.takeIf { isChapterFile(type, listed.file) } ?: return null
        return ChapterFile(name, group, listed.lastModified.coerceAtLeast(0L))
    }

    private fun StorageFile.sortedChildren(): List<ListedStorageFile> = listWithDetails()
        .filterNot { it.name.orEmpty().startsWith('.') }
        .sortedWith { a, b -> a.name.orEmpty().compareToCaseInsensitiveNaturalOrder(b.name.orEmpty()) }

    /** A chapter's file, in [group], the folder it lies in, or straight in the title's folder. */
    private class ChapterFile(val name: String, val group: String?, val lastModified: Long)
}
