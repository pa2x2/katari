package tachiyomi.source.local.io

import tachiyomi.core.common.storage.StorageFile

/**
 * What lies in the local source's folder: [seriesDirectories], which it lists, and [looseChapters], archives and epubs
 * beside them, which it can't list until each is in a folder of its own.
 */
class LocalFolderContents(
    val seriesDirectories: List<StorageFile>,
    val looseChapters: List<StorageFile>,
)
