package app.katari.entry.interactions.manga.enhancement.artifact

import app.katari.entry.interactions.manga.download.DownloadProvider
import app.katari.image.enhancement.api.result.KeptEnhancedImages
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import java.io.IOException

/**
 * Enhanced pages of downloaded chapters, kept in a folder beside the chapter download they were made from. Pages are
 * enhanced into an unfinished folder, which takes the finished name once every page is, so a chapter reads as enhanced
 * only when it is whole.
 */
internal class MangaChapterEnhancementStore(
    private val provider: DownloadProvider,
) {
    private val mutableChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits after a chapter's enhancement was finished or deleted through this store. */
    val changes: Flow<Unit> = mutableChanges.asSharedFlow()

    /** Those of [chapters] whose pages are all enhanced, found with one listing of the entry's download folder. */
    suspend fun enhancedChapters(chapters: List<EntryChapter>, entry: Entry, source: UnifiedSource): Set<Long> =
        withIOContext {
            val entryDir = provider.findEntryDir(entry.downloadFolderTitle, source) ?: return@withIOContext emptySet()
            val names = entryDir.listFiles().orEmpty().mapNotNullTo(HashSet()) { it.name }
            chapters
                .filter { chapter ->
                    provider.getValidChapterDirNames(chapter.name, chapter.scanlator, chapter.url)
                        .firstOrNull { it in names }
                        ?.let { provider.getChapterEnhancementDirName(it) in names } == true
                }
                .mapTo(HashSet()) { it.id }
        }

    /** The chapter's finished enhanced pages, or `null` when it has none. */
    suspend fun read(chapter: EntryChapter, entry: Entry, source: UnifiedSource): KeptEnhancedImages? =
        withIOContext {
            val (entryDir, artifact) = locate(chapter, entry, source) ?: return@withIOContext null
            entryDir.findFile(provider.getChapterEnhancementDirName(artifact.name()))
                ?.takeIf { it.isDirectory }
                ?.let(::StorageFolderKeptImages)
        }

    /**
     * The folder the chapter's pages are enhanced into until [finish], keeping pages enhanced by an earlier run.
     *
     * @throws IOException when the chapter is not downloaded or the folder cannot be made.
     */
    suspend fun unfinished(chapter: EntryChapter, entry: Entry, source: UnifiedSource): KeptEnhancedImages =
        withIOContext {
            val (entryDir, artifact) = locate(chapter, entry, source)
                ?: throw IOException("Chapter ${chapter.id} is not downloaded")
            val name = provider.getChapterEnhancementPartialDirName(artifact.name())
            StorageFolderKeptImages(entryDir.createDirectory(name) ?: throw IOException("Could not create $name"))
        }

    /**
     * Makes the chapter's unfinished enhanced pages its finished ones, replacing any it had.
     *
     * @throws IOException when there are none or the folder cannot be renamed.
     */
    suspend fun finish(chapter: EntryChapter, entry: Entry, source: UnifiedSource) {
        withIOContext {
            val (entryDir, artifact) = locate(chapter, entry, source)
                ?: throw IOException("Chapter ${chapter.id} is not downloaded")
            val name = provider.getChapterEnhancementDirName(artifact.name())
            val unfinished = entryDir.findFile(provider.getChapterEnhancementPartialDirName(artifact.name()))
                ?: throw IOException("Chapter ${chapter.id} has no enhanced pages")
            entryDir.findFile(name)?.delete()
            unfinished.renameTo(name) ?: throw IOException("Could not rename the enhanced pages to $name")
        }
        mutableChanges.tryEmit(Unit)
    }

    /** Deletes the chapter's enhanced pages, finished or not, and keeps its download. */
    suspend fun delete(chapter: EntryChapter, entry: Entry, source: UnifiedSource) {
        withIOContext {
            val (entryDir, artifact) = locate(chapter, entry, source) ?: return@withIOContext
            listOf(
                provider.getChapterEnhancementDirName(artifact.name()),
                provider.getChapterEnhancementPartialDirName(artifact.name()),
            ).forEach { entryDir.findFile(it)?.delete() }
        }
        mutableChanges.tryEmit(Unit)
    }

    /** The entry's download folder and the chapter's folder or archive in it, if the chapter is downloaded. */
    private suspend fun locate(
        chapter: EntryChapter,
        entry: Entry,
        source: UnifiedSource,
    ): Pair<StorageFile, StorageFile>? {
        val (entryDir, artifacts) = provider.findChapterDirs(listOf(chapter), entry, source)
        val artifact = artifacts.firstOrNull() ?: return null
        return entryDir?.let { it to artifact }
    }

    private fun StorageFile.name(): String = checkNotNull(name) { "Chapter download has no name" }
}
