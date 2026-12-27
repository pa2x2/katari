package tachiyomi.source.local.title

import app.katari.localtitle.file.TitleFile
import tachiyomi.core.common.storage.ListedStorageFile
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.source.local.comic.LocalComicFolder

/** A file or folder of a title in this device's storage. */
internal class StoredTitleFile(private val listed: ListedStorageFile) : TitleFile<StoredTitleFile> {
    val file: StorageFile get() = listed.file

    override val name: String get() = listed.name.orEmpty()
    override val isFolder: Boolean get() = listed.isDirectory

    val size: Long get() = listed.length.takeIf { it >= 0 } ?: file.length()
    val modifiedAt: Long get() = listed.lastModified.takeIf { it >= 0 } ?: file.lastModified()

    override fun files(): List<StoredTitleFile> =
        file.listWithDetails().filter { it.name != null }.map(::StoredTitleFile)

    override fun holdsPictures(): Boolean = LocalComicFolder.holdsPictures(file)

    companion object {
        /** [file], whose size and time Android's storage is asked for only where they matter. */
        fun of(file: StorageFile) =
            StoredTitleFile(ListedStorageFile(file, file.name, file.isDirectory, length = -1, lastModified = -1))
    }
}
