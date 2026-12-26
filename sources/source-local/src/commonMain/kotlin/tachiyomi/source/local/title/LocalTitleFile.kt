package tachiyomi.source.local.title

import tachiyomi.core.common.storage.ListedStorageFile
import tachiyomi.core.common.storage.StorageFile

/** A file of a title, or the folder of pictures that is a comic's chapter. */
class LocalTitleFile(
    val file: StorageFile,
    /** Where it lies in the title's folder, with `/` between folders. */
    val path: String,
    val isPictureFolder: Boolean,
    /** In bytes; of a folder, all its files together. */
    val size: Long,
    /** In epoch milliseconds; of a folder, when the latest of its files or the folder itself changed. */
    val modifiedAt: Long,
) {
    companion object {
        /** [file] as the storage has it now. */
        fun of(file: StorageFile, path: String, isPictureFolder: Boolean): LocalTitleFile {
            val listed = ListedStorageFile(file, file.name, file.isDirectory, file.length(), file.lastModified())
            return of(listed, path, isPictureFolder)
        }

        internal fun of(listed: ListedStorageFile, path: String, isPictureFolder: Boolean): LocalTitleFile {
            if (!isPictureFolder) return LocalTitleFile(listed.file, path, false, listed.length, listed.lastModified)
            val pictures = listed.file.listWithDetails().filterNot { it.isDirectory }
            val modifiedAt = (pictures + listed).maxOf { it.lastModified }
            return LocalTitleFile(listed.file, path, true, pictures.sumOf { it.length }, modifiedAt)
        }
    }
}
