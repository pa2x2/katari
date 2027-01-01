package eu.kanade.tachiyomi.data.backup.destination

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.backup.storage.BackupWorkingFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import tachiyomi.domain.storage.DocumentUri
import java.io.File
import java.io.IOException

/**
 * Backups downloaded from destinations that keep them elsewhere, for restoring to read. A download lands in the app's
 * own files rather than its cache, so a restore that goes on after the app restarts still finds it. Only the latest
 * one is kept: restores run one at a time, and fetching another means the person moved on.
 */
@Inject
@SingleIn(AppScope::class)
class FetchedBackups(private val workingFiles: BackupWorkingFiles) {
    private val fetching = Mutex()

    /**
     * The local copy of [backup] from [destination], which [download] writes into the file it is given when there is
     * none yet.
     */
    suspend fun fetch(
        destination: BackupDestination,
        backup: StoredBackup,
        download: suspend (File) -> Unit,
    ): DocumentUri = fetching.withLock {
        val folder = workingFiles.fetchedDirectory.toFile()
        // A destination's names for its backups may be anything, such as a path
        val fetched = File(folder, "${destination.id}-${backup.id.replace(UNSAFE, "_")}.tachibk")
        if (!fetched.exists()) {
            withContext(Dispatchers.IO) {
                folder.listFiles()?.forEach { it.delete() }
                folder.mkdirs()
            }
            val partial = File(folder, "${fetched.name}.part")
            try {
                download(partial)
                withContext(Dispatchers.IO) {
                    if (!partial.renameTo(fetched)) throw IOException("Couldn't keep the downloaded backup")
                }
            } finally {
                partial.delete()
            }
        }
        DocumentUri(fetched.toURI().toString())
    }

    private companion object {
        val UNSAFE = Regex("[^A-Za-z0-9._-]")
    }
}
