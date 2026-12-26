package tachiyomi.source.local.io

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.domain.storage.service.StorageManager

/** The folders in the storage location that hold the person's own titles, one folder for each entry type. */
@Inject
@SingleIn(AppScope::class)
class LocalSourceFileSystem(private val storageManager: StorageManager) {

    /** What the folders of all types hold together. */
    fun getContents(): LocalFolderContents = EntryType.entries.map(::getContents).reduce(LocalFolderContents::plus)

    fun getContents(type: EntryType): LocalFolderContents {
        val (directories, files) = storageManager.getLocalSourceDirectory(type)?.listFiles().orEmpty()
            .filterNot { it.name.orEmpty().startsWith('.') }
            .partition { it.isDirectory }
        return LocalFolderContents(
            titleDirectories = directories.distinctBy { it.name },
            looseFiles = files.filter { isChapterFile(type, it) },
        )
    }

    /** The folder of the title of [type] at [url]; null where there is none. */
    fun getTitleDirectory(type: EntryType, url: String): StorageFile? {
        return storageManager.getLocalSourceDirectory(type)
            ?.findFile(url)
            ?.takeIf { it.isDirectory }
    }

    fun getTitleFiles(type: EntryType, url: String): List<StorageFile> {
        return getTitleDirectory(type, url)?.listFiles().orEmpty()
    }
}
