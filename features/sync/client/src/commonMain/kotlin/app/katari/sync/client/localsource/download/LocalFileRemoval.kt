package app.katari.sync.client.localsource.download

import app.katari.sync.client.kind.localtitle.id
import app.katari.sync.client.localsource.file.describes
import app.katari.sync.records.localtitle.LocalTitleId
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
        val id = title.id
        val directory = fileSystem.getTitleDirectory(title.type, title.folder) ?: return@withContext
        paths.forEach { path ->
            locks.withLock(id, path) {
                val folder = fileSystem.folderOf(directory, path) ?: return@withLock
                parts.forget(id, path, folder)
                delete(id, path, folder)
            }
        }
        fileSystem.deleteEmptyFolders(directory, paths)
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
}
