package tachiyomi.source.local.io

import tachiyomi.core.common.storage.ListedStorageFile

/**
 * What lies in the local source's folders: [titleDirectories], which it lists, and [looseFiles], chapters and episodes
 * beside them, which it can't list until each is in a folder of its own.
 */
class LocalFolderContents(
    val titleDirectories: List<ListedStorageFile>,
    val looseFiles: List<ListedStorageFile>,
) {
    operator fun plus(other: LocalFolderContents) = LocalFolderContents(
        titleDirectories = titleDirectories + other.titleDirectories,
        looseFiles = looseFiles + other.looseFiles,
    )
}
