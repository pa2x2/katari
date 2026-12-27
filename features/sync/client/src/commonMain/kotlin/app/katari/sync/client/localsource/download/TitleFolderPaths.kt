package app.katari.sync.client.localsource.download

import tachiyomi.core.common.storage.StorageFile
import tachiyomi.source.local.io.LocalSourceFileSystem

/** The folder that holds what lies at [path] in the title's [directory]; null where there is none. */
internal fun LocalSourceFileSystem.folderOf(directory: StorageFile, path: String): StorageFile? =
    path.parent?.let { findFile(directory, it) } ?: directory.takeIf { path.parent == null }

/** Takes away the folders that held nothing but the files that were at [paths], the title's own [directory] last. */
internal fun LocalSourceFileSystem.deleteEmptyFolders(directory: StorageFile, paths: Collection<String>) {
    paths.flatMap { path -> generateSequence(path.parent) { it.parent } }
        .distinct()
        .sortedByDescending { it.count { char -> char == '/' } }
        .forEach { path -> findFile(directory, path)?.deleteIfEmpty() }
    directory.deleteIfEmpty()
}

private fun StorageFile.deleteIfEmpty() {
    if (listFiles()?.isEmpty() == true) delete()
}

/** The path of the folder this path's file lies in; null for the title's own. */
internal val String.parent: String? get() = substringBeforeLast('/', missingDelimiterValue = "").ifEmpty { null }
