package app.katari.sync.client.kind.localtitle

import app.katari.sync.client.file.local.isPlainFileName
import app.katari.sync.client.payload.SourceReference
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.source.identity.SourceIdScheme
import tachiyomi.source.local.server.LocalTitleKey

/** A title of the local source, the same one on every device whose folder for it has the same name. */
data class LocalTitleId(
    /** As `entries.type` stores it. */
    val type: String,
    /** The name of its folder, which is its entries' url. */
    val folder: String,
) {
    constructor(type: EntryType, folder: String) : this(type.name.lowercase(), folder)

    constructor(title: LocalTitleKey) : this(title.type, title.folder)

    /** Null for a type only a later version of the app has. */
    val entryType: EntryType? get() = EntryType.entries.find { it.name.equals(type, ignoreCase = true) }

    /** The title as the local source names it; null for a type only a later version of the app has. */
    val key: LocalTitleKey? get() = entryType?.let { LocalTitleKey(it, folder) }

    /** Whether [folder] names one folder and [path], if any, a file in it, as a record of a title always should. */
    fun canHold(path: String? = null): Boolean =
        isPlainFileName(folder) && (path == null || path.split('/').all(::isPlainFileName))

    companion object {
        /** The local source as records of its entries name it. */
        val SOURCE = SourceReference(SourceIdScheme.LOCAL.key, 0)
    }
}
