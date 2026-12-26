package tachiyomi.source.local.image

import app.katari.core.image.decode.isImageFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.storage.MediaScanner
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.nameWithoutExtension
import tachiyomi.source.local.LocalEntryMetadata
import tachiyomi.source.local.io.LocalSourceFileSystem
import java.io.InputStream

private const val DEFAULT_COVER_NAME = "cover.jpg"

@Inject
@SingleIn(AppScope::class)
class LocalCoverManager(
    private val fileSystem: LocalSourceFileSystem,
    private val mediaScanner: MediaScanner,
) {

    /** The cover the person put beside the files of the title of [type] at [url]. */
    fun find(type: EntryType, url: String): StorageFile? = findPicture(type, url, "cover")

    /** The wide picture the person put there to show behind the title's details. */
    internal fun findBackground(type: EntryType, url: String): StorageFile? = findPicture(type, url, "background")

    private fun findPicture(type: EntryType, url: String, name: String): StorageFile? {
        return fileSystem.getTitleFiles(type, url)
            .filter { it.isFile && it.nameWithoutExtension.equals(name, ignoreCase = true) }
            // Get the first actual image
            .firstOrNull { isImageFile(it.name) { it.openInputStream() } }
    }

    internal fun update(
        entry: LocalEntryMetadata,
        inputStream: InputStream,
    ): StorageFile? {
        val directory = fileSystem.getTitleDirectory(entry.type, entry.url)
        if (directory == null) {
            inputStream.close()
            return null
        }

        val targetFile = find(entry.type, entry.url) ?: directory.createFile(DEFAULT_COVER_NAME)!!

        inputStream.use { input ->
            targetFile.openOutputStream().use { output ->
                input.copyTo(output)
            }
        }

        mediaScanner.exclude(directory)

        entry.thumbnailUrl = targetFile.uri
        return targetFile
    }

    fun update(type: EntryType, url: String, inputStream: InputStream): StorageFile? {
        return update(LocalEntryMetadata(type = type, url = url, title = url), inputStream)
    }
}
