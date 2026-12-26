package tachiyomi.source.local.io

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.storage.MediaScanner
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.domain.storage.service.StorageManager

/** The folders in the storage location that hold the person's own titles, one folder for each entry type. */
@Inject
@SingleIn(AppScope::class)
class LocalSourceFileSystem(
    private val storageManager: StorageManager,
    private val mediaScanner: MediaScanner,
) {

    /** What the folders of all types hold together. */
    fun getContents(): LocalFolderContents = EntryType.entries.map(::getContents).reduce(LocalFolderContents::plus)

    fun getContents(type: EntryType): LocalFolderContents {
        val directory = storageManager.getLocalSourceDirectory(type)
        // Or the pages would show among the person's photos
        directory?.let(mediaScanner::exclude)
        val (directories, files) = directory?.listFiles().orEmpty()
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

    /**
     * The file at [path] in the title's [directory], null where there is none.
     *
     * @throws IllegalArgumentException for a path that could lead out of the folder.
     */
    fun findFile(directory: StorageFile, path: String): StorageFile? {
        val names = path.split('/')
        require(names.none { it.isBlank() || it == "." || it == ".." }) { "Not a path in the title's folder: $path" }
        return names.fold<String, StorageFile?>(directory) { folder, name -> folder?.findFile(name) }
    }

    fun getTitleFiles(type: EntryType, url: String): List<StorageFile> {
        return getTitleDirectory(type, url)?.listFiles().orEmpty()
    }
}
