package app.katari.sync.client

import app.katari.localtitle.LocalTitleKey
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.file.titlesFolder
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CoroutineScope
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.storage.FolderProvider
import tachiyomi.core.common.storage.PathStorageFile
import tachiyomi.core.common.storage.PathStorageFileResolver
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.domain.storage.service.StoragePreferences
import tachiyomi.source.local.download.LocalChapterFiles
import tachiyomi.source.local.download.MissingChapterFiles
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.ServerTitleFile
import tachiyomi.source.local.title.LocalTitleFile
import tachiyomi.source.local.title.LocalTitleFolder
import tachiyomi.source.local.title.LocalTitleFolders
import tachiyomi.source.local.title.LocalTitleInside
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/**
 * A device's local source over the storage folder [directory], with a real folder per title, whose files are episodes
 * that say nothing about themselves inside. [put] stands for the person copying a file there a while ago.
 */
internal class TestTitleFolders(private val directory: File, scope: CoroutineScope) :
    LocalTitleFolders, LocalChapterFiles {
    val storage = StorageManager(
        files = PathStorageFileResolver(),
        mediaScanner = {},
        storagePreferences = StoragePreferences(NoDefaultFolder, InMemoryPreferenceStore()).apply {
            baseStorageDirectory.set(directory.apply { mkdirs() }.toURI().toString())
        },
        ownFolder = null,
        scope = scope,
    )
    val fileSystem = LocalSourceFileSystem(storage, mediaScanner = {})

    fun put(title: String, path: String, content: String) {
        val file = folder(title).resolve(path)
        file.parentFile.mkdirs()
        file.writeText(content)
        check(file.setLastModified((Clock.System.now() - 1.hours).toEpochMilliseconds()))
    }

    fun folder(title: String): File = directory.resolve(EntryType.ANIME.titlesFolder).resolve(title)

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

    override suspend fun isMissing(type: EntryType, chapterUrl: String): Boolean = throw UnsupportedOperationException()

    override suspend fun missingFiles(type: EntryType, chapterUrl: String): MissingChapterFiles? =
        throw UnsupportedOperationException()

    // An episode here is all of its files
    override suspend fun missingBesideChapters(title: LocalTitleKey): List<ServerTitleFile> = emptyList()

    override suspend fun missingOutsideChapters(title: LocalTitleKey): List<ServerTitleFile> = emptyList()

    override suspend fun isShown(title: LocalTitleKey, path: String): Boolean = false

    override suspend fun filesLeavingWith(title: LocalTitleKey, chapterUrls: Collection<String>): Set<String> =
        throw UnsupportedOperationException()

    private object NoDefaultFolder : FolderProvider {
        override fun directory(): File = throw UnsupportedOperationException()

        override fun path(): String = ""
    }
}
