package app.katari.localtitle

import eu.kanade.tachiyomi.source.entry.EntryType

/** A title of the local source: the same on every device whose folder for it has the same name. */
data class LocalTitleKey(
    val type: EntryType,
    /** The name of its folder, which is its entries' url. */
    val folder: String,
)
