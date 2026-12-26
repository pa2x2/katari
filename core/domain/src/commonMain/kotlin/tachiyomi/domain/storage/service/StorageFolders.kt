package tachiyomi.domain.storage.service

import eu.kanade.tachiyomi.source.entry.EntryType

/**
 * The folders the app keeps inside the storage location the user picks, named the same on every platform so a
 * location moved between devices is read the same.
 */
object StorageFolders {
    const val AUTOMATIC_BACKUPS = "autobackup"
    const val DOWNLOADS = "downloads"

    /** The folder with the person's own titles of [type], which the local source reads. */
    fun localSource(type: EntryType): String = when (type) {
        EntryType.MANGA -> "local"
        // Aniyomi's name, so a location shared or taken over from it is read as it is
        EntryType.ANIME -> "localanime"
        EntryType.BOOK -> "localbooks"
    }
}
