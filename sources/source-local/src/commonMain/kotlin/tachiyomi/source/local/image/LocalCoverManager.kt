package tachiyomi.source.local.image

import app.katari.core.image.decode.isImageFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.nameWithoutExtension
import tachiyomi.source.local.details.LocalTitleDetails
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.io.LocalSourceFileSystem
import java.io.InputStream

private const val DEFAULT_COVER_NAME = "cover.jpg"

/**
 * The pictures of a title: those its `details.json` lists, or else the ones in its folder named for what they are. The
 * `directory` asked about is the title's folder, and `files` what is straight in it.
 */
@Inject
@SingleIn(AppScope::class)
class LocalCoverManager(
    private val fileSystem: LocalSourceFileSystem,
    private val detailsReader: LocalTitleDetailsReader,
) {
    internal fun findCover(directory: StorageFile, files: List<StorageFile>, details: LocalTitleDetails?) =
        find(directory, files, details?.cover, "cover")

    /** The wide picture shown behind the title's details. */
    internal fun findBackground(directory: StorageFile, files: List<StorageFile>, details: LocalTitleDetails?) =
        find(directory, files, details?.background, "background")

    private fun find(directory: StorageFile, files: List<StorageFile>, listed: String?, name: String): StorageFile? =
        listed?.ifBlank { null }?.let { detailsReader.findPicture(directory, it) }
            // The name first: Android's storage is asked again for whether each is a file
            ?: files.filter { it.nameWithoutExtension.equals(name, ignoreCase = true) && it.isFile }
                .firstOrNull { isImageFile(it.name) { it.openInputStream() } }

    /** Saves [inputStream] as the cover of the title of [type] at [url], in place of the one there. */
    fun update(type: EntryType, url: String, inputStream: InputStream) {
        inputStream.use { input ->
            val directory = fileSystem.getTitleDirectory(type, url) ?: return
            val files = directory.listFiles().orEmpty()
            val details = detailsReader.read(files)
            check(type != EntryType.MANGA || details?.coverIsPage != true) { "The cover of $url is a chapter's page" }
            val target = findCover(directory, files, details) ?: directory.createFile(DEFAULT_COVER_NAME)!!
            target.openOutputStream().use { val _ = input.copyTo(it) }
        }
    }

    /** Whether the listed cover is in a folder that is a comic's chapter, whose page would be lost. */
    private val LocalTitleDetails.coverIsPage: Boolean
        get() {
            val folder = cover?.substringBeforeLast('/', "")?.ifEmpty { null } ?: return false
            return chapters?.any { it.file == folder } ?: folder.split('/').none { it.startsWith('.') }
        }
}
