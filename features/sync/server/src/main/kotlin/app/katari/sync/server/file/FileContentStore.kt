package app.katari.sync.server.file

import app.katari.sync.protocol.file.FileCategory
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.walk

/**
 * File contents in the data directory: `files/<account id>/<covers|fonts>/<first two hex digits>/<sha256>`, named by
 * content so a file two devices upload is stored once, `account-backups/<account id>/<backup id>` for the backups
 * accounts keep, apart from the synced files so deleting those leaves them, `partial-files/<account id>/` for the files
 * whose parts are still arriving, which the next part finds again after a restart ([PartialFiles]), and `uploads/` for
 * what a request is sending. Nothing in `uploads/` is complete once the server stops, so [prepare] empties it.
 */
class FileContentStore(dataDirectory: Path) {
    private val files = dataDirectory.resolve("files")
    private val partialFiles = dataDirectory.resolve("partial-files")
    private val uploads = dataDirectory.resolve("uploads")
    private val accountBackups = dataDirectory.resolve("account-backups")

    @OptIn(kotlin.io.path.ExperimentalPathApi::class)
    fun prepare() {
        files.createDirectories()
        uploads.deleteRecursively()
        uploads.createDirectories()
    }

    fun pathOf(file: StoredFile): Path = files
        .resolve(file.accountId.toString())
        .resolve(file.category.folder)
        .resolve(file.sha256.take(2))
        .resolve(file.sha256)

    fun exists(file: StoredFile): Boolean = pathOf(file).exists()

    fun partialPathOf(file: StoredFile): Path = partialFiles
        .resolve(file.accountId.toString())
        .resolve("${file.category.folder}-${file.sha256}")

    /** Of a file that has no name of its own until all of it came ([UnnamedUploads]). */
    fun partialPathOf(accountId: Long, uploadId: String): Path = partialFiles
        .resolve(accountId.toString())
        .resolve("upload-$uploadId")

    fun partialPaths(): List<Path> =
        if (partialFiles.exists()) partialFiles.walk().toList() else emptyList()

    fun newUpload(): Path = Files.createTempFile(uploads, "upload-", "")

    /** How many bytes more of files the server's disk takes, with [KEPT_FREE] left. */
    fun freeSpace(): Long {
        val disk = Files.getFileStore(uploads)
        // Some network folders don't tell their size
        if (disk.totalSpace <= 0) return Long.MAX_VALUE
        return (disk.usableSpace - KEPT_FREE).coerceAtLeast(0)
    }

    fun moveIntoPlace(upload: Path, file: StoredFile) {
        val target = pathOf(file)
        target.parent.createDirectories()
        Files.move(upload, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    fun backupPath(accountId: Long, backupId: Long): Path =
        accountBackups.resolve(accountId.toString()).resolve(backupId.toString())

    fun moveBackupIntoPlace(upload: Path, accountId: Long, backupId: Long) {
        val target = backupPath(accountId, backupId)
        target.parent.createDirectories()
        Files.move(upload, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    fun deleteBackup(accountId: Long, backupId: Long) {
        backupPath(accountId, backupId).deleteIfExists()
    }

    fun delete(file: StoredFile) {
        pathOf(file).deleteIfExists()
    }

    @OptIn(kotlin.io.path.ExperimentalPathApi::class)
    fun deleteAccount(accountId: Long) {
        files.resolve(accountId.toString()).deleteRecursively()
        partialFiles.resolve(accountId.toString()).deleteRecursively()
    }

    @OptIn(kotlin.io.path.ExperimentalPathApi::class)
    fun deleteAccountBackups(accountId: Long) {
        accountBackups.resolve(accountId.toString()).deleteRecursively()
    }

    private val FileCategory.folder: String
        get() = when (this) {
            FileCategory.COVER -> "covers"
            FileCategory.FONT -> "fonts"
            FileCategory.SUBTITLE -> "subtitles"
            FileCategory.UPSCALER -> "upscalers"
            FileCategory.LOCAL_TITLE -> "local-titles"
        }

    private companion object {
        // Without room for the database and for what requests are sending, nothing syncs any more for any account
        const val KEPT_FREE = 100L * 1024 * 1024
    }
}
