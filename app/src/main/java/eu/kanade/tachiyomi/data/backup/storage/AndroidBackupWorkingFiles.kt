package eu.kanade.tachiyomi.data.backup.storage

import android.content.Context
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.createFileInCacheDir
import okio.Path
import okio.Path.Companion.toOkioPath
import java.io.File

@Inject
class AndroidBackupWorkingFiles(private val context: Context) : BackupWorkingFiles {
    override val scratchDirectory: Path
        get() = context.cacheDir.toOkioPath()

    override val outboxDirectory: Path
        get() = File(context.filesDir, "backup-outbox").toOkioPath()

    override val fetchedDirectory: Path
        get() = File(context.filesDir, "backup-fetched").toOkioPath()

    override val beforeChangesDirectory: Path
        get() = File(context.filesDir, "backups-before-changes").toOkioPath()

    override fun newRestoreErrorLog(): Path = context.createFileInCacheDir("katari_restore_error.txt").toOkioPath()
}
