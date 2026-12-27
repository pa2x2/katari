package app.katari.sync.client.localsource.download

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.katari.localtitle.LocalTitleKey
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.file.isPictureFile
import app.katari.localtitle.file.namesInPath
import app.katari.sync.client.kind.localtitle.id
import app.katari.sync.client.kind.localtitle.key
import app.katari.sync.client.localsource.file.describes
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.source.local.download.LocalChapterFiles
import tachiyomi.source.local.io.LocalSourceFileSystem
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
    private val chapterFiles: Lazy<LocalChapterFiles>,
) {
    /**
     * Downloads the file at [path] of [title], unless something is there already. [onProgress] hears how many of its
     * bytes have come.
     *
     * @throws ServerFileException where it can't.
     */
    suspend fun download(title: LocalTitleKey, path: String, onProgress: (Long) -> Unit) = withContext(Dispatchers.IO) {
        val id = title.id
        locks.withLock(id, path) {
            val file = handler.awaitOneOrNull { sync_local_sourceQueries.file(id.type, id.folder, path) }
                ?: throw ServerFileException(ServerFileProblem.GONE_FROM_SERVER)
            if (file.sender != null) throw ServerFileException(ServerFileProblem.NOT_SENT_YET)
            val folder = folderFor(title, path)
            if (folder.findFile(file.name) != null) return@withLock
            if (!folder.takesName(file.name)) throw ServerFileException(ServerFileProblem.NAME_NOT_ALLOWED)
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
     * Brings the file at [path] of [title] to what another device made of it, unless it was changed here as well. Of
     * those the person put here themselves only what the title is shown with follows, such as its cover: a chapter, or
     * a page of one, nobody could give back.
     *
     * @throws ServerFileException where it can't.
     */
    suspend fun update(title: LocalTitleId, path: String) = withContext(Dispatchers.IO) {
        locks.withLock(title, path) {
            val file = handler.awaitOneOrNull { sync_local_sourceQueries.file(title.type, title.folder, path) }
            val copy = handler.awaitOneOrNull { sync_local_sourceQueries.copy(title.type, title.folder, path) }
            if (file == null || file.sender != null || copy == null) return@withLock
            if (copy.agreed_sha256 != copy.sha256 || copy.sha256 == file.sha256) return@withLock
            if (!copy.downloaded && !isAboutTitle(title, path)) return@withLock
            val directory = title.entryType?.let { fileSystem.getTitleDirectory(it, title.folder) } ?: return@withLock
            val here = fileSystem.findFile(directory, path) ?: return@withLock
            fun isUnchanged() = LocalTitleFile.of(here, path, copy.is_picture_folder)
                .let { copy.describes(it) && !it.holdsFolders }
            if (!isUnchanged()) return@withLock
            val folder = fileSystem.folderOf(directory, path) ?: return@withLock
            val part = parts.bring(title, file, folder, onProgress = {})
            if (isUnchanged()) {
                if (!here.delete()) throw ServerFileException(ServerFileProblem.STORAGE_UNAVAILABLE)
                put(title, file, part, isDownload = copy.downloaded, replaces = true)
            } else {
                parts.forget(title, path, folder)
            }
        }
    }

    /**
     * Puts [here], a download whose file another device moved in the folder of [title], at its [path] now, which spares
     * downloading it again. Returns false where it can't be there.
     */
    suspend fun move(title: LocalTitleKey, here: StorageFile, path: String): Boolean = withContext(Dispatchers.IO) {
        val id = title.id
        locks.withLock(id, path) {
            val file = handler.awaitOneOrNull { sync_local_sourceQueries.file(id.type, id.folder, path) }
                ?: return@withLock false
            val folder = try {
                folderFor(title, path)
            } catch (e: ServerFileException) {
                logcat(LogPriority.WARN, e) { "A file of a local title can't be where another device moved it" }
                return@withLock false
            }
            if (folder.findFile(file.name) != null || !folder.takesName(file.name)) return@withLock false
            val placed = here.moveTo(folder, file.name) ?: return@withLock false
            noteDownload(id, file, placed, isDownload = true)
            true
        }
    }

    private suspend fun put(
        title: LocalTitleId,
        file: FileRow,
        part: StorageFile,
        isDownload: Boolean,
        replaces: Boolean = false,
    ) {
        val placed = part.renameTo(file.name) ?: throw ServerFileException(ServerFileProblem.STORAGE_UNAVAILABLE)
        noteDownload(title, file, placed, isDownload, replaces)
    }

    private suspend fun noteDownload(
        title: LocalTitleId,
        file: FileRow,
        placed: StorageFile,
        isDownload: Boolean,
        replaces: Boolean = false,
    ) {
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
            if (replaces) {
                // The app read the title as it heard of the change, when the old file was still here
                sync_local_sourceQueries.noteNews(title.type, title.folder, file.path, isNew = false)
            }
            // Deleted from the account while it came
            if (!sync_local_sourceQueries.fileExists(title.type, title.folder, file.path).awaitAsOne()) {
                sync_local_sourceQueries.letDownloadGo(title.type, title.folder, file.path)
            }
        }
    }

    /** The folder in the storage here for what lies at [path] of [title], made where there is none. */
    private suspend fun folderFor(title: LocalTitleKey, path: String): StorageFile = locks.withFolderLock {
        val folders = listOf(title.folder) + namesInPath(path).dropLast(1)
        val titles = storage.getLocalSourceDirectory(title.type)
            ?: throw ServerFileException(ServerFileProblem.STORAGE_UNAVAILABLE)
        folders.fold(titles) { folder, name ->
            folder.findFile(name)?.takeIf { it.isDirectory } ?: folder.makeFolder(name)
        }
    }

    private fun StorageFile.makeFolder(name: String): StorageFile {
        val made = createDirectory(name)
        if (made != null && findFile(name) != null) return made
        // Android's storage gives a folder another name where it can't have this one
        if (made != null && made.listFiles()?.isEmpty() == true) made.delete()
        throw ServerFileException(
            if (name.any { it in OFTEN_REFUSED_IN_NAMES }) {
                ServerFileProblem.NAME_NOT_ALLOWED
            } else {
                ServerFileProblem.STORAGE_UNAVAILABLE
            },
        )
    }

    private suspend fun isAboutTitle(title: LocalTitleId, path: String): Boolean {
        if (path == LocalTitleDetailsFile.NAME) return true
        val key = title.key?.takeIf { isPictureFile(path.substringAfterLast('/')) } ?: return false
        return try {
            chapterFiles.value.isShown(key, path)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The title's own page tells what is wrong
            logcat(LogPriority.WARN, e) { "Can't tell what a local title is shown with" }
            false
        }
    }

    private val FileRow.name: String get() = path.substringAfterLast('/')
}
