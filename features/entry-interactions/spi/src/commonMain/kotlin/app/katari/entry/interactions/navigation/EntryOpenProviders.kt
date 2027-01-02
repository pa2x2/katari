package app.katari.entry.interactions.navigation

import app.katari.core.platform.PlatformContext
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.service.MergeKind

/** Opens a child in the type's viewer, its reader or player, through the destination the platform puts it in. */
interface EntryOpenProcessor {
    fun open(context: PlatformContext, entry: Entry, chapter: EntryChapter, options: EntryOpenOptions)
}

/** Picks the child that continuing an entry opens. The pick needs no viewer, so a type contributes it everywhere. */
interface EntryContinueProcessor {
    /**
     * Picks the chapter to continue with. [chapters] are only the ones Continue can land on, the unread ones and the read
     * ones with unfinished progress, of those the entry's list shows, across its merge members and in no particular
     * order; the pick can't depend on the chapters left out. A versions merge ([mergeKind]) gets its read chapters too,
     * since a chapter read in one title is read in all. [progressStates] can still hold progress of other chapters,
     * which must not be picked.
     */
    fun findNext(
        entry: Entry,
        chapters: List<EntryChapter>,
        progressStates: List<EntryProgressState>,
        mergeKind: MergeKind,
    ): EntryChapter?
}
