package tachiyomi.source.local.title

import app.katari.localtitle.file.TitleFile
import tachiyomi.core.common.storage.ListedStorageFile
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.source.local.comic.LocalComicFolder

/** A file or folder of a title in this device's storage. */
internal class StoredTitleFile(val listed: ListedStorageFile) : TitleFile<StoredTitleFile> {
    override val name: String get() = listed.name.orEmpty()
    override val isFolder: Boolean get() = listed.isDirectory

    override fun files(): List<StoredTitleFile> =
        listed.file.listWithDetails().filter { it.name != null }.map(::StoredTitleFile)

    override fun holdsPictures(): Boolean = LocalComicFolder.holdsPictures(listed.file)

    companion object {
        /** [file] where its size and time don't matter, which Android's storage would be asked for one by one. */
        fun of(file: StorageFile) =
            StoredTitleFile(ListedStorageFile(file, file.name, file.isDirectory, length = -1, lastModified = -1))
    }
}
