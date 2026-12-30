package app.katari.desktop.backup

import app.katari.desktop.storage.DesktopDirectories
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.storage.BackupWorkingFiles
import java.io.File

@Inject
class DesktopBackupWorkingFiles(private val directories: DesktopDirectories) : BackupWorkingFiles {
    override val scratchDirectory: File
        get() = directories.cache.toFile()

    override val outboxDirectory: File
        get() = directories.data.resolve("backup-outbox").toFile()

    override val fetchedDirectory: File
        get() = directories.data.resolve("backup-fetched").toFile()

    override val beforeChangesDirectory: File
        get() = directories.data.resolve("backups-before-changes").toFile()

    override fun newRestoreErrorLog(): File {
        val file = directories.cache.resolve("katari_restore_error.txt").toFile()
        file.delete()
        file.createNewFile()
        return file
    }
}
