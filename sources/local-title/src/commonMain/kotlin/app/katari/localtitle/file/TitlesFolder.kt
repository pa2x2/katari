package app.katari.localtitle.file

import eu.kanade.tachiyomi.source.entry.EntryType

/**
 * The name of the folder with the person's own titles of this type, each in a folder of its own: in the storage
 * location of an app, the same on every platform so one moved between devices is read the same, and in the folder a
 * sync server imports from.
 */
val EntryType.titlesFolder: String
    get() = when (this) {
        EntryType.MANGA -> "local"
        // Aniyomi's name, so a location shared or taken over from it is read as it is
        EntryType.ANIME -> "localanime"
        EntryType.BOOK -> "localbooks"
    }
