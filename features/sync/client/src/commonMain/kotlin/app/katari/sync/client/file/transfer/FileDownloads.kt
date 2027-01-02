package app.katari.sync.client.file.transfer

import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.sync.client.file.local.contentOf
import app.katari.sync.client.file.local.stored
import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.client.server.asDownloadTarget
import app.katari.sync.protocol.file.FileReference
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Files on their way here from the server. What has come of one is kept in the app's cache under the name of its
 * content, so a download cut off carries on from there the next time.
 */
@Inject
class FileDownloads(private val directories: AppPrivateDirectories) {
    /**
     * Downloads [file], checks it against its name and hands it to [use], which it lasts for. Anything but
     * [DownloadResult.DOWNLOADED] leaves nothing of it here.
     */
    internal suspend fun download(
        client: SyncServerClient,
        file: FileReference,
        use: suspend (File) -> Unit,
    ): DownloadResult {
        val target = withContext(Dispatchers.IO) { File(folder().apply { mkdirs() }, file.partName) }
        val result = client.downloadChecked(file, target.asDownloadTarget()) {
            withContext(Dispatchers.IO) { contentOf(target) }
        }
        if (result == DownloadResult.DOWNLOADED) use(target)
        withContext(Dispatchers.IO) { target.delete() }
        return result
    }

    /** Deletes what has come of files nothing waits for any more, all but [wanted]. */
    suspend fun forgetAllBut(wanted: Collection<FileReference>) = withContext(Dispatchers.IO) {
        val names = wanted.mapTo(HashSet()) { it.partName }
        folder().listFiles().orEmpty().filterNot { it.name in names }.forEach { it.delete() }
    }

    private fun folder() = File(directories.cache.toFile(), "sync-files")

    private val FileReference.partName get() = "${category.stored}-$sha256.part"
}
