package eu.kanade.tachiyomi.data.backup.storage

import app.katari.core.platform.storage.AppPrivateDirectories
import dev.zacsweers.metro.Inject
import okio.FileSystem
import okio.Path
import okio.SYSTEM

/** The app's own files that creating and restoring a backup need besides the backup itself. */
@Inject
class BackupWorkingFiles(private val directories: AppPrivateDirectories) {
    /** Where a backup being written keeps the parts it can only copy into the backup once they are complete. */
    val scratchDirectory: Path
        get() = directories.cache

    /** Where backups wait for their destinations, kept across restarts unlike a cache. */
    val outboxDirectory: Path
        get() = directories.files / "backup-outbox"

    /** Where a backup downloaded from a destination stays until the restore reading it is done. */
    val fetchedDirectory: Path
        get() = directories.files / "backup-fetched"

    /** The backups made before a change that replaces or deletes a lot. */
    val beforeChangesDirectory: Path
        get() = directories.files / "backups-before-changes"

    /** A new, empty file to list what a restore could not restore in, replacing the previous restore's. */
    fun newRestoreErrorLog(): Path =
        (directories.cache / "katari_restore_error.txt").also { FileSystem.SYSTEM.write(it) {} }
}
