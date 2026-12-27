package app.katari.sync.client.localsource.download

import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.localtitle.chapter.PictureFolder
import app.katari.sync.client.connection.AccountServer
import app.katari.sync.client.file.local.ContentDigest
import app.katari.sync.client.file.local.contentOf
import app.katari.sync.client.localsource.file.LocalFileContents
import app.katari.sync.client.server.DownloadTarget
import app.katari.sync.client.server.SyncFailure
import app.katari.sync.client.server.asDownloadTarget
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.payload.SyncedFile
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.ServerFileException
import tachiyomi.source.local.server.ServerFileProblem
import tachiyomi.source.local.title.LocalTitleFile
import java.io.File
import java.io.InputStream
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import app.katari.sync.data.Sync_local_source_files as FileRow

/**
 * Files of local titles on their way here. Each comes into the folder it is meant for, as moving gigabytes there
 * afterwards could take as long again, under a name the local source leaves out; a download that was cut off goes on
 * from what is there.
 */
@Inject
class LocalFileParts(
    private val handler: DatabaseHandler,
    private val server: AccountServer,
    private val contents: LocalFileContents,
    private val storage: StorageManager,
    private val fileSystem: LocalSourceFileSystem,
    private val directories: AppPrivateDirectories,
) {
    /**
     * Brings all of [file], a file of [title], into [folder] and returns it, checked and only to be given its name.
     * [onProgress] hears how many of its bytes have come.
     *
     * @throws ServerFileException where it can't.
     */
    internal suspend fun bring(
        title: LocalTitleId,
        file: FileRow,
        folder: StorageFile,
        onProgress: (Long) -> Unit,
    ): StorageFile = withContext(Dispatchers.IO) {
        val before = handler.awaitOneOrNull { sync_local_sourceQueries.part(title.type, title.folder, file.path) }
        if (before != null && before.sha256 != file.sha256) deletePart(file.path, before.sha256, folder)
        handler.await {
            sync_local_sourceQueries.putPart(
                type = title.type,
                folder = title.folder,
                path = file.path,
                sha256 = file.sha256,
                askedAt = now(),
            )
        }
        val text = file.text?.encodeToByteArray()?.takeIf { contentOf(it.inputStream()).sha256 == file.sha256 }
        try {
            when {
                text != null -> partIn(folder, file).also { part ->
                    storing { part.openOutputStream().use { it.write(text) } }
                    onProgress(file.size)
                }
                file.is_picture_folder -> bringFolder(file, folder, onProgress)
                else -> bringFile(file, folder, onProgress)
            }
        } catch (e: StorageFailure) {
            val isFull = folder.availableBytes() in 0..LEAST_FREE_BYTES
            throw ServerFileException(
                if (isFull) ServerFileProblem.NO_SPACE else ServerFileProblem.STORAGE_UNAVAILABLE,
                e,
            )
        }
    }

    /** Forgets what came of the file at [path] in [folder], which nothing waits for any more. */
    internal suspend fun forget(title: LocalTitleId, path: String, folder: StorageFile) {
        val part = handler.awaitOneOrNull { sync_local_sourceQueries.part(title.type, title.folder, path) } ?: return
        withContext(Dispatchers.IO) { deletePart(path, part.sha256, folder) }
        handler.await { sync_local_sourceQueries.forgetPart(title.type, title.folder, path) }
    }

    /** Forgets what came of files nothing has asked for in days, which would take up space for good. */
    suspend fun forgetOld() = withContext(Dispatchers.IO) {
        val old = handler.awaitList {
            sync_local_sourceQueries.partsAskedBefore(now() - KEPT.inWholeMilliseconds)
        }
        old.forEach { part ->
            val title = LocalTitleId(part.type, part.folder)
            val type = title.entryType ?: return@forEach
            // On a card that was taken out it is still there when the card comes back
            if (storage.getLocalSourceDirectory(type) == null) return@forEach
            val folder = fileSystem.getTitleDirectory(type, part.folder)?.let { directory ->
                if ('/' in part.path) fileSystem.findFile(directory, part.path.substringBeforeLast('/')) else directory
            }
            if (folder != null) deletePart(part.path, part.sha256, folder)
            handler.await { sync_local_sourceQueries.forgetPart(part.type, part.folder, part.path) }
        }
    }

    private suspend fun bringFile(file: FileRow, folder: StorageFile, onProgress: (Long) -> Unit): StorageFile {
        val part = partIn(folder, file)
        requireSpace(folder, file.size - part.length())
        load(file, StoredDownload(part), onProgress) {
            contents.contentOf(LocalTitleFile.of(part, file.path, isPictureFolder = false))
        }
        return part
    }

    private suspend fun bringFolder(file: FileRow, folder: StorageFile, onProgress: (Long) -> Unit): StorageFile {
        requireSpace(folder, file.size)
        val pack = packOf(file.path, file.sha256).also { it.parentFile?.mkdirs() }
        load(file, CachedDownload(pack.asDownloadTarget()), onProgress) { contentOf(pack) }
        val name = partName(file.path, file.sha256)
        folder.findFile(name)?.delete()
        val part = folder.createDirectory(name) ?: throw ServerFileException(ServerFileProblem.STORAGE_UNAVAILABLE)
        withContext(Dispatchers.IO) {
            storing {
                PictureFolder.unpack(pack.inputStream().buffered()) { picture, content ->
                    ensureActive()
                    val target = part.createFile(picture)
                        ?: throw ServerFileException(ServerFileProblem.STORAGE_UNAVAILABLE)
                    target.openOutputStream().use { val _ = content.copyTo(it) }
                }
            }
            pack.delete()
        }
        return part
    }

    /** Downloads [file] into [target], until what [read] finds in it is right. */
    private suspend fun load(
        file: FileRow,
        target: DownloadTarget,
        onProgress: (Long) -> Unit,
        read: suspend () -> SyncedFile?,
    ) {
        val client = server.client() ?: throw ServerFileException(ServerFileProblem.SERVER_UNREACHABLE)
        val reference = FileReference(FileCategory.LOCAL_TITLE, file.sha256, file.size)
        var goesOn = target.length() > 0
        while (true) {
            val isThere = try {
                client.downloadFile(reference, target, onProgress)
            } catch (e: SyncFailure) {
                throw ServerFileException(ServerFileProblem.SERVER_UNREACHABLE, e)
            }
            if (!isThere) throw ServerFileException(ServerFileProblem.GONE_FROM_SERVER)
            if (read() == SyncedFile(file.sha256, file.size)) return
            target.open(append = false).close()
            // What was there before may have been cut off while it was written, as when the power went
            if (!goesOn) throw ServerFileException(ServerFileProblem.DAMAGED)
            goesOn = false
        }
    }

    private fun partIn(folder: StorageFile, file: FileRow): StorageFile =
        folder.createFile(partName(file.path, file.sha256))
            ?: throw ServerFileException(ServerFileProblem.STORAGE_UNAVAILABLE)

    private fun requireSpace(folder: StorageFile, bytes: Long) {
        val available = folder.availableBytes()
        if (available >= 0 && available - bytes < LEAST_FREE_BYTES) {
            throw ServerFileException(ServerFileProblem.NO_SPACE)
        }
    }

    private fun deletePart(path: String, sha256: String, folder: StorageFile) {
        folder.findFile(partName(path, sha256))?.delete()
        packOf(path, sha256).delete()
    }

    private fun packOf(path: String, sha256: String) = File(contents.packs, "${partId(path, sha256)}.part")

    // Begins as the files systems leave beside others, which are no part of a title
    private fun partName(path: String, sha256: String) = "._${partId(path, sha256).take(16)}.part"

    /** Of the path too, as two files with the same content may be on their way at once. */
    private fun partId(path: String, sha256: String) = contentOf("$path\n$sha256".byteInputStream()).sha256

    private fun now() = Clock.System.now().toEpochMilliseconds()

    private companion object {
        val KEPT = 3.days

        /** Left free, as a device without any space stops working. */
        const val LEAST_FREE_BYTES = 200L * 1024 * 1024
    }
}
