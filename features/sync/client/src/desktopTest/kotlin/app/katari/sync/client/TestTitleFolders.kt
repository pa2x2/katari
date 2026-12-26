package app.katari.sync.client

import app.katari.localtitle.chapter.ChapterInside
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.storage.PathStorageFile
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.source.local.title.LocalTitleFile
import tachiyomi.source.local.title.LocalTitleFolder
import tachiyomi.source.local.title.LocalTitleFolders
import tachiyomi.source.local.title.LocalTitleInside
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/**
 * A device's local source over real folders in [directory], one per title, whose files are episodes that say nothing
 * about themselves inside. [put] stands for the person copying a file there a while ago.
 */
internal class TestTitleFolders(private val directory: File) : LocalTitleFolders {
    fun put(title: String, path: String, content: String) {
        val file = folder(title).resolve(path)
        file.parentFile.mkdirs()
        file.writeText(content)
        check(file.setLastModified((Clock.System.now() - 1.hours).toEpochMilliseconds()))
    }

    fun folder(title: String): File = directory.resolve(title)

    override suspend fun readFolder(type: EntryType, url: String): LocalTitleFolder? {
        val root = folder(url).takeIf { it.isDirectory } ?: return null
        val files = root.walk().filter { it.isFile }.map { file ->
            LocalTitleFile(
                file = PathStorageFile(file.toPath()),
                path = file.relativeTo(root).invariantSeparatorsPath,
                isPictureFolder = false,
                size = file.length(),
                modifiedAt = file.lastModified(),
            )
        }.toList()
        return LocalTitleFolder(files, chapters = files.mapTo(HashSet()) { it.path }, details = null)
    }

    override suspend fun readTitleInside(type: EntryType, url: String): LocalTitleInside? =
        LocalTitleInside(details = null, cover = null).takeIf { folder(url).isDirectory }

    override suspend fun readChapterInside(type: EntryType, file: StorageFile): ChapterInside? = null
}
