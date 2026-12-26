package app.katari.sync.client.localsource.download

import app.katari.sync.client.kind.localtitle.key
import app.katari.sync.client.localsource.file.describes
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.LocalTitleKey
import tachiyomi.source.local.title.LocalTitleFile
import app.katari.sync.data.Sync_local_source_copies as Copy

/**
 * Deletes the files here that were deleted from the account and are to go with that: what was downloaded, and the
 * person's own once they asked for it. One changed here since stays, as nobody has another copy of it.
 */
@Inject
class LocalFileDeletions(
    private val handler: DatabaseHandler,
    private val storage: StorageManager,
    private val fileSystem: LocalSourceFileSystem,
    private val downloads: LocalFileDownloads,
    private val parts: LocalFileParts,
    private val locks: LocalFileLocks,
) {
    /** Goes on until cancelled. */
    suspend fun follow() = workOn(handler.subscribeToList { sync_local_sourceQueries.goingCopies() }) { deleteAll() }

    /** Returns false when some have to be tried again. */
    internal suspend fun deleteAll(): Boolean = withContext(Dispatchers.IO) {
        handler.awaitList { sync_local_sourceQueries.goingCopies() }
            .groupBy { LocalTitleId(it.type, it.folder) }
            .map { (title, copies) -> delete(title, copies) }
            .all { it }
    }

    private suspend fun delete(title: LocalTitleId, copies: List<Copy>): Boolean {
        val key = title.key ?: return true
        val directory = fileSystem.getTitleDirectory(key.type, key.folder)
        // The files are still there once the card is back in
        if (directory == null && storageIsAway(key)) return false
        val areDone = copies.map { copy ->
            locks.withLock(title, copy.path) { delete(title, key, copy, directory) }
        }
        directory?.let { fileSystem.deleteEmptyFolders(it, copies.map(Copy::path)) }
        return areDone.all { it }
    }

    private suspend fun delete(
        title: LocalTitleId,
        key: LocalTitleKey,
        copy: Copy,
        directory: StorageFile?,
    ): Boolean {
        // It may have come back to the account meanwhile
        val isGoing = handler.awaitOneOrNull { sync_local_sourceQueries.copy(title.type, title.folder, copy.path) }
            ?.goes == true
        if (!isGoing) return true
        val folder = directory?.let { fileSystem.folderOf(it, copy.path) }
        val here = folder?.findFile(copy.path.substringAfterLast('/'))
        if (here != null) {
            parts.forget(title, copy.path, folder)
            if (!copy.describes(LocalTitleFile.of(here, copy.path, copy.is_picture_folder))) {
                handler.await(inTransaction = true) {
                    sync_local_sourceQueries.keepAfterAll(title.type, title.folder, copy.path)
                    sync_local_sourceQueries.ownWhatStays(title.type, title.folder, copy.path)
                }
                return true
            }
            if (!moves(title, key, copy, here) && !here.delete()) return false
        }
        handler.await { sync_local_sourceQueries.forgetCopy(title.type, title.folder, copy.path) }
        return true
    }

    /** Whether another device only moved the file, or named it otherwise, and it is where it belongs now. */
    private suspend fun moves(title: LocalTitleId, key: LocalTitleKey, copy: Copy, here: StorageFile): Boolean {
        if (!copy.downloaded) return false
        val movedTo = handler.awaitList {
            sync_local_sourceQueries.filesNotHereLike(title.type, title.folder, copy.sha256, copy.is_picture_folder)
        }
        return movedTo.any { path -> downloads.move(key, here, path) }
    }

    /** Whether the titles of this type can't be seen at all, as where a card is out whose empty folder is left. */
    private fun storageIsAway(title: LocalTitleKey): Boolean =
        storage.getLocalSourceDirectory(title.type)?.listFiles().isNullOrEmpty()
}
