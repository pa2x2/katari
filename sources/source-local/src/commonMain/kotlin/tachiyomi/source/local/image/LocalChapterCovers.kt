package tachiyomi.source.local.image

import app.katari.core.image.decode.isImageFile
import app.katari.core.platform.storage.AppPrivateDirectories
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.util.lang.Hash
import tachiyomi.core.common.storage.StorageFile
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The covers taken out of the first chapter of titles without a cover picture beside them. They are kept in the app's own files: nothing is
 * written into the person's folders, and opening every title for each list would be slow.
 */
@Inject
@SingleIn(AppScope::class)
class LocalChapterCovers(private val directories: AppPrivateDirectories) {

    private val folder: File
        get() = File(directories.noBackupFiles, "local_chapter_covers").apply { mkdirs() }

    /**
     * The address of the cover of the title of [type] at [titleUrl], which [readCover] takes out of its [firstChapter]
     * the first time and after that changed; null where the chapter has none.
     */
    internal fun get(
        type: EntryType,
        titleUrl: String,
        firstChapter: StorageFile,
        readCover: () -> ByteArray?,
    ): String? {
        val cover =
            File(folder, "${Hash.md5("$type/$titleUrl")}-${firstChapter.length()}-${firstChapter.lastModified()}")
        if (!cover.exists()) {
            val image = readCover()?.takeIf { bytes -> isImageFile("") { bytes.inputStream() } }
            val written = File.createTempFile("cover", null, folder)
            // An empty file stands for a chapter without a cover, which is then not opened again
            written.writeBytes(image ?: ByteArray(0))
            val _ = Files.move(written.toPath(), cover.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        return cover.takeIf { it.length() > 0L }?.toPath()?.toUri()?.toString()
    }
}
