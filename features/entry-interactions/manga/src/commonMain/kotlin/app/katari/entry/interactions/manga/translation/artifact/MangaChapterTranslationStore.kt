package app.katari.entry.interactions.manga.translation.artifact

import app.katari.entry.interactions.manga.download.DownloadProvider
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.openInputStream
import tachiyomi.core.common.storage.openOutputStream
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import java.io.IOException

/**
 * Stored translations of downloaded chapters, kept beside the chapter download they were made from. A translation that
 * stopped before its last page is kept under a name of its own, so the chapter doesn't count as translated.
 */
internal class MangaChapterTranslationStore(
    private val provider: DownloadProvider,
) {
    private val mutableChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits after a stored translation was written or deleted through this store. */
    val changes: Flow<Unit> = mutableChanges.asSharedFlow()

    /** Those of [chapters] that have a stored translation, found with one listing of the entry's download folder. */
    suspend fun translatedChapters(chapters: List<EntryChapter>, entry: Entry, source: UnifiedSource): Set<Long> =
        withIOContext {
            val entryDir = provider.findEntryDir(entry.downloadFolderTitle, source) ?: return@withIOContext emptySet()
            val names = entryDir.listFiles().orEmpty().mapNotNullTo(HashSet()) { it.name }
            chapters
                .filter { chapter ->
                    provider.getValidChapterDirNames(chapter.name, chapter.scanlator, chapter.url)
                        .firstOrNull { it in names }
                        ?.let { provider.getChapterTranslationFileName(it) in names } == true
                }
                .mapTo(HashSet()) { it.id }
        }

    /** The chapter's stored translation, else its unfinished one; `null` when it has neither or it cannot be read. */
    suspend fun read(chapter: EntryChapter, entry: Entry, source: UnifiedSource): MangaChapterTranslation? =
        withIOContext {
            val (entryDir, artifact) = locate(chapter, entry, source) ?: return@withIOContext null
            entryDir.read(provider.getChapterTranslationFileName(artifact))
                ?: entryDir.read(provider.getChapterTranslationPartialFileName(artifact.name()))
        }

    /** The pages of the chapter an earlier run translated before it stopped, if they are kept. */
    suspend fun readUnfinished(
        chapter: EntryChapter,
        entry: Entry,
        source: UnifiedSource,
    ): MangaChapterTranslation? = withIOContext {
        val (entryDir, artifact) = locate(chapter, entry, source) ?: return@withIOContext null
        entryDir.read(provider.getChapterTranslationPartialFileName(artifact.name()))
    }

    private fun StorageFile.read(name: String): MangaChapterTranslation? {
        val file = findFile(name)?.takeIf { it.isFile } ?: return null
        val text = try {
            file.openInputStream().use { it.readBytes().decodeToString() }
        } catch (_: IOException) {
            return null
        }
        return MangaChapterTranslationFormat.decode(text)
    }

    /**
     * Replaces the chapter's stored translation, an unfinished one included.
     *
     * @throws IOException when the chapter is not downloaded or the file cannot be written.
     */
    suspend fun write(
        chapter: EntryChapter,
        entry: Entry,
        source: UnifiedSource,
        translation: MangaChapterTranslation,
    ) = replace(chapter, entry, source, translation, provider::getChapterTranslationFileName) { entryDir, artifact ->
        entryDir.findFile(provider.getChapterTranslationPartialFileName(artifact))?.delete()
    }

    /**
     * Keeps the pages of [translation], which stopped before the chapter's last one.
     *
     * @throws IOException when the chapter is not downloaded or the file cannot be written.
     */
    suspend fun writeUnfinished(
        chapter: EntryChapter,
        entry: Entry,
        source: UnifiedSource,
        translation: MangaChapterTranslation,
    ) = replace(chapter, entry, source, translation, provider::getChapterTranslationPartialFileName)

    /**
     * Writes [translation] as the file named by [nameOf], then calls [onReplaced], both with the chapter's artifact. The
     * file is written under a temporary name first, so an interrupted write never leaves a file that reads as a
     * translation.
     */
    private suspend fun replace(
        chapter: EntryChapter,
        entry: Entry,
        source: UnifiedSource,
        translation: MangaChapterTranslation,
        nameOf: (artifactName: String) -> String,
        onReplaced: (entryDir: StorageFile, artifactName: String) -> Unit = { _, _ -> },
    ) = withIOContext {
        val (entryDir, artifact) = locate(chapter, entry, source)
            ?: throw IOException("Chapter ${chapter.id} is not downloaded")
        val name = nameOf(artifact.name())
        val temporaryName = provider.getChapterTranslationTemporaryFileName(artifact)
        entryDir.findFile(temporaryName)?.delete()
        val temporary = entryDir.createFile(temporaryName)
            ?: throw IOException("Could not create $temporaryName")
        try {
            val encoded = MangaChapterTranslationFormat.encode(translation).encodeToByteArray()
            temporary.openOutputStream().use { it.write(encoded) }
            entryDir.findFile(name)?.delete()
            if (temporary.renameTo(name) == null) throw IOException("Could not rename $temporaryName")
        } catch (error: Throwable) {
            temporary.delete()
            throw error
        }
        onReplaced(entryDir, artifact.name())
        mutableChanges.tryEmit(Unit)
    }

    /** Deletes the unfinished translations of those of [chapters] that have one, found with one listing. */
    suspend fun deleteUnfinished(chapters: List<EntryChapter>, entry: Entry, source: UnifiedSource) {
        withIOContext {
            val entryDir = provider.findEntryDir(entry.downloadFolderTitle, source) ?: return@withIOContext
            val files = entryDir.listFiles().orEmpty().mapNotNull { file -> file.name?.let { it to file } }.toMap()
            chapters.forEach { chapter ->
                provider.getValidChapterDirNames(chapter.name, chapter.scanlator, chapter.url)
                    .firstNotNullOfOrNull { files[provider.getChapterTranslationPartialFileName(it)] }
                    ?.delete()
            }
        }
        mutableChanges.tryEmit(Unit)
    }

    /** Deletes the chapter's stored translation, unfinished or not, and keeps its download. */
    suspend fun delete(chapter: EntryChapter, entry: Entry, source: UnifiedSource) {
        withIOContext {
            val (entryDir, artifact) = locate(chapter, entry, source) ?: return@withIOContext
            entryDir.findFile(provider.getChapterTranslationFileName(artifact))?.delete()
            entryDir.findFile(provider.getChapterTranslationPartialFileName(artifact.name()))?.delete()
            entryDir.findFile(provider.getChapterTranslationTemporaryFileName(artifact))?.delete()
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
