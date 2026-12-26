package app.katari.sync.client.localsource.download

import app.katari.localtitle.file.namesInPath
import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.client.localsource.file.describes
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.LocalTitleKey
import tachiyomi.source.local.server.ServerFileException
import tachiyomi.source.local.server.ServerFileProblem
import tachiyomi.source.local.title.LocalTitleFile
import app.katari.sync.data.Sync_local_source_files as FileRow

/** Puts files of local titles from the server in their places in the titles' folders here. */
@Inject
class LocalFileDownloads(
    private val handler: DatabaseHandler,
    private val storage: StorageManager,
    private val fileSystem: LocalSourceFileSystem,
    private val parts: LocalFileParts,
    private val locks: LocalFileLocks,
) {
    /**
     * Downloads the file at [path] of [title], unless something is there already. [onProgress] hears how many of its
     * bytes have come.
     *
     * @throws ServerFileException where it can't.
     */
    suspend fun download(title: LocalTitleKey, path: String, onProgress: (Long) -> Unit) = withContext(Dispatchers.IO) {
        val id = LocalTitleId(title)
        locks.withLock(id, path) {
            val file = handler.awaitOneOrNull { sync_local_sourceQueries.file(id.type, id.folder, path) }
                ?: throw ServerFileException(ServerFileProblem.GONE_FROM_SERVER)
            if (file.sender != null) throw ServerFileException(ServerFileProblem.NOT_SENT_YET)
            val folder = folderFor(title, path)
            if (folder.findFile(file.name) != null) return@withLock
            if (!folder.takes(file.name)) throw ServerFileException(ServerFileProblem.NAME_NOT_ALLOWED)
            val part = parts.bring(id, file, folder, onProgress)
            // The person may have put one there meanwhile
            if (folder.findFile(file.name) == null) {
                put(id, file, part, isDownload = true)
            } else {
                parts.forget(id, path, folder)
            }
        }
    }

    /**
     * Brings the file at [path] of [title] to what another device made of it, unless it was changed here as well.
     *
     * @throws ServerFileException where it can't.
     */
    suspend fun update(title: LocalTitleId, path: String) = withContext(Dispatchers.IO) {
        locks.withLock(title, path) {
            val file = handler.awaitOneOrNull { sync_local_sourceQueries.file(title.type, title.folder, path) }
            val copy = handler.awaitOneOrNull { sync_local_sourceQueries.copy(title.type, title.folder, path) }
            if (file == null || file.sender != null || copy == null) return@withLock
            if (copy.agreed_sha256 != copy.sha256 || copy.sha256 == file.sha256) return@withLock
            val directory = title.entryType?.let { fileSystem.getTitleDirectory(it, title.folder) } ?: return@withLock
            val here = fileSystem.findFile(directory, path) ?: return@withLock
            fun isUnchanged() = copy.describes(LocalTitleFile.of(here, path, copy.is_picture_folder))
            if (!isUnchanged()) return@withLock
            val folder = if ('/' in path) {
                fileSystem.findFile(directory, path.substringBeforeLast('/')) ?: return@withLock
            } else {
                directory
            }
            val part = parts.bring(title, file, folder, onProgress = {})
            if (isUnchanged()) {
                if (!here.delete()) throw ServerFileException(ServerFileProblem.STORAGE_UNAVAILABLE)
                put(title, file, part, isDownload = copy.downloaded)
            } else {
                parts.forget(title, path, folder)
            }
        }
    }

    private suspend fun put(title: LocalTitleId, file: FileRow, part: StorageFile, isDownload: Boolean) {
        val placed = part.renameTo(file.name) ?: throw ServerFileException(ServerFileProblem.STORAGE_UNAVAILABLE)
        val here = LocalTitleFile.of(placed, file.path, file.is_picture_folder)
        handler.await(inTransaction = true) {
            sync_local_sourceQueries.putDownloaded(
                type = title.type,
                folder = title.folder,
                path = file.path,
                isPictureFolder = file.is_picture_folder,
                diskSize = here.size,
                modifiedAt = here.modifiedAt,
                sha256 = file.sha256,
                size = file.size,
                downloaded = isDownload,
            )
            sync_local_sourceQueries.forgetPart(title.type, title.folder, file.path)
        }
    }

    /** The folder in the storage here for what lies at [path] of [title], made where there is none. */
    private fun folderFor(title: LocalTitleKey, path: String): StorageFile {
        val folders = listOf(title.folder) + namesInPath(path).dropLast(1)
        val titles = storage.getLocalSourceDirectory(title.type)
            ?: throw ServerFileException(ServerFileProblem.STORAGE_UNAVAILABLE)
        return folders.fold(titles) { folder, name ->
            folder.findFile(name)?.takeIf { it.isDirectory } ?: folder.makeFolder(name)
        }
    }

    private fun StorageFile.makeFolder(name: String): StorageFile {
        val made = createDirectory(name)
        if (made != null && findFile(name) != null) return made
        // Android's storage gives a folder another name where it can't have this one
        if (made != null && made.listFiles()?.isEmpty() == true) made.delete()
        throw ServerFileException(
            if (name.any { it in OFTEN_REFUSED }) {
                ServerFileProblem.NAME_NOT_ALLOWED
            } else {
                ServerFileProblem.STORAGE_UNAVAILABLE
            },
        )
    }

    /** Whether the storage can hold a file called [name], found out before gigabytes came for nothing. */
    private fun StorageFile.takes(name: String): Boolean {
        if (name.none { it in OFTEN_REFUSED }) return true
        val made = createFile(name)
        return (made != null && findFile(name) != null).also { made?.delete() }
    }

    private val FileRow.name: String get() = path.substringAfterLast('/')

    private companion object {
        /** What names on Android and on cards made for it can't hold, but those on other systems do. */
        const val OFTEN_REFUSED = "\"*:<>?\\|"
    }
}
