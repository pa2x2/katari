package app.katari.desktop.backup

import app.katari.desktop.storage.DesktopDirectories
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.storage.BackupWorkingFiles
import okio.Path
import okio.Path.Companion.toOkioPath
import java.nio.file.Files

@Inject
class DesktopBackupWorkingFiles(private val directories: DesktopDirectories) : BackupWorkingFiles {
    override val scratchDirectory: Path
        get() = directories.cache.toOkioPath()

    override val outboxDirectory: Path
        get() = directories.data.resolve("backup-outbox").toOkioPath()

    override val fetchedDirectory: Path
        get() = directories.data.resolve("backup-fetched").toOkioPath()

    override val beforeChangesDirectory: Path
        get() = directories.data.resolve("backups-before-changes").toOkioPath()

    override fun newRestoreErrorLog(): Path {
        val file = directories.cache.resolve("katari_restore_error.txt")
        Files.deleteIfExists(file)
        return Files.createFile(file).toOkioPath()
    }
}
