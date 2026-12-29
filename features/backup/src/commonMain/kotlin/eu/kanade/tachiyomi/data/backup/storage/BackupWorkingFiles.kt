package eu.kanade.tachiyomi.data.backup.storage

import app.katari.core.common.platform.PlatformFacility
import java.io.File

/** The app's own files that creating and restoring a backup need besides the backup itself. */
@PlatformFacility
interface BackupWorkingFiles {
    /** Where a backup being written keeps the parts it can only copy into the backup once they are complete. */
    val scratchDirectory: File

    /** The app's own folder where backups wait for their destinations, kept across restarts unlike a cache. */
    val outboxDirectory: File

    /** The app's own folder for a backup downloaded from a destination, kept until the restore reading it is done. */
    val fetchedDirectory: File

    /** The app's own folder for the backups made before a change that replaces or deletes a lot. */
    val beforeChangesDirectory: File

    /** A new, empty file to list what a restore could not restore in, replacing the previous restore's. */
    fun newRestoreErrorLog(): File
}
