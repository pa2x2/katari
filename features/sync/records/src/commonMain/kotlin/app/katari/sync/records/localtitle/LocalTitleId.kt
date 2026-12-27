package app.katari.sync.records.localtitle

import app.katari.sync.records.file.isPlainFileName
import eu.kanade.tachiyomi.source.entry.EntryType

/** A title of the local source, the same one on every device whose folder for it has the same name. */
data class LocalTitleId(
    /** As `entries.type` stores it. */
    val type: String,
    /** The name of its folder, which is its entries' url. */
    val folder: String,
) {
    constructor(type: EntryType, folder: String) : this(type.name.lowercase(), folder)

    /** Null for a type only a later version of the app has. */
    val entryType: EntryType? get() = EntryType.entries.find { it.name.equals(type, ignoreCase = true) }

    /** Whether [folder] names one folder and [path], if any, a file in it, as a record of a title always should. */
    fun canHold(path: String? = null): Boolean =
        isPlainFileName(folder) && (path == null || path.split('/').all(::isPlainFileName))
}
