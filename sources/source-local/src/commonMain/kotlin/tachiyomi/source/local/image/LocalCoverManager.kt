package tachiyomi.source.local.image

import app.katari.core.image.decode.isImageFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.nameWithoutExtension
import tachiyomi.source.local.io.LocalSourceFileSystem
import java.io.InputStream

private const val DEFAULT_COVER_NAME = "cover.jpg"

@Inject
@SingleIn(AppScope::class)
class LocalCoverManager(private val fileSystem: LocalSourceFileSystem) {

    /** The cover the person put beside the files of the title of [type] at [url]. */
    fun find(type: EntryType, url: String): StorageFile? = findPicture(type, url, "cover")

    /** The wide picture the person put there to show behind the title's details. */
    internal fun findBackground(type: EntryType, url: String): StorageFile? = findPicture(type, url, "background")

    private fun findPicture(type: EntryType, url: String, name: String): StorageFile? {
        return fileSystem.getTitleFiles(type, url)
            // The name first: Android's storage is asked again for whether each is a file
            .filter { it.nameWithoutExtension.equals(name, ignoreCase = true) && it.isFile }
            // Get the first actual image
            .firstOrNull { isImageFile(it.name) { it.openInputStream() } }
    }

    /** Saves [inputStream] as the cover [find] finds, in place of the one there. */
    fun update(type: EntryType, url: String, inputStream: InputStream) {
        inputStream.use { input ->
            val directory = fileSystem.getTitleDirectory(type, url) ?: return
            val target = find(type, url) ?: directory.createFile(DEFAULT_COVER_NAME)!!
            target.openOutputStream().use { val _ = input.copyTo(it) }
        }
    }
}
