package app.katari.entry.interactions.navigation

import app.katari.core.platform.PlatformContext
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Feature-owned gate for every shared way of opening an Entry child. */
interface EntryOpenFeature {
    fun isApplicable(type: EntryType): Boolean

    /** Opens [chapter] in its reader or player. Call it on the main thread: on desktop it navigates the window. */
    fun open(
        context: PlatformContext,
        entry: Entry,
        chapter: EntryChapter,
        options: EntryOpenOptions = EntryOpenOptions(),
    ): EntryOpenResult
}

sealed interface EntryOpenResult {
    data object Opened : EntryOpenResult

    data object Inapplicable : EntryOpenResult
}
