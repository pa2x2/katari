package app.katari.sync.client.localsource.download

import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.client.localsource.file.describes
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.LocalTitleKey
import tachiyomi.source.local.title.LocalTitleFile

/** Deletes files of local titles here that the server has as well, so they can be downloaded again. */
@Inject
class LocalFileRemoval(
    private val handler: DatabaseHandler,
    private val fileSystem: LocalSourceFileSystem,
    private val parts: LocalFileParts,
    private val locks: LocalFileLocks,
) {
    /** Deletes those of [paths] in the folder of [title] that were downloaded, and what came of others so far. */
    suspend fun delete(title: LocalTitleKey, paths: Collection<String>) = withContext(Dispatchers.IO) {
        val id = LocalTitleId(title)
        val directory = fileSystem.getTitleDirectory(title.type, title.folder) ?: return@withContext
        paths.forEach { path ->
            locks.withLock(id, path) {
                val folder = directory.folderOf(path) ?: return@withLock
                parts.forget(id, path, folder)
                delete(id, path, folder)
            }
        }
        deleteEmptyFolders(directory, paths)
    }

    private suspend fun delete(title: LocalTitleId, path: String, folder: StorageFile) {
        val copy = handler.awaitOneOrNull { sync_local_sourceQueries.copy(title.type, title.folder, path) }
        if (copy == null || !copy.downloaded || copy.agreed_sha256 != copy.sha256) return
        val there = handler.awaitOneOrNull { sync_local_sourceQueries.file(title.type, title.folder, path) }
        // A server that lost it may be getting it back from this very copy
        if (there == null || there.sender != null) return
        val here = folder.findFile(path.substringAfterLast('/'))
        val isGone = when {
            here == null -> true
            copy.describes(LocalTitleFile.of(here, path, copy.is_picture_folder)) -> here.delete()
            else -> false
        }
        if (isGone) handler.await { sync_local_sourceQueries.forgetCopy(title.type, title.folder, path) }
    }

    /** Takes away the folders that held nothing but what was deleted, that of the title itself last. */
    private fun deleteEmptyFolders(directory: StorageFile, paths: Collection<String>) {
        paths.flatMap { path -> generateSequence(path.parent) { it.parent } }
            .distinct()
            .sortedByDescending { it.count { char -> char == '/' } }
            .forEach { path -> fileSystem.findFile(directory, path)?.deleteIfEmpty() }
        directory.deleteIfEmpty()
    }

    private fun StorageFile.deleteIfEmpty() {
        if (listFiles()?.isEmpty() == true) delete()
    }

    private fun StorageFile.folderOf(path: String): StorageFile? =
        path.parent?.let { fileSystem.findFile(this, it) } ?: takeIf { path.parent == null }

    private val String.parent: String? get() = substringBeforeLast('/', missingDelimiterValue = "").ifEmpty { null }
}
