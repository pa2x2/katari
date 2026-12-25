package app.katari.entry.interactions.manga.download

import logcat.LogPriority
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.system.logcat

/**
 * Returns the folder ready to be renamed to [newName]: as it is, or moved to a temporary name first when only the
 * capitalization changes, which a storage that ignores case wouldn't take as a rename. Returns `null` when that move
 * fails.
 */
internal fun StorageFile.readyForRename(newName: String): StorageFile? {
    if (!name.equals(newName, ignoreCase = true)) return this
    return renameTo(newName + Downloader.TMP_DIR_SUFFIX).also { moved ->
        if (moved == null) logcat(LogPriority.ERROR) { "Failed to rename download: $name" }
    }
}
