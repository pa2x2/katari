package app.katari.entry.interactions.host

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import tachiyomi.data.Database
import tachiyomi.data.entry.EntryMapper

/**
 * Swaps what a merged entry keeps on its main title (its name, notes, chapter sort and filters, library pin and update
 * mode) between [previousMainId] and [mainId] when another title becomes the main one, so the merged entry keeps them
 * and the previous main title gets back what the new one held on its own. Picking the previous title again swaps them
 * back, and nothing is lost either way.
 */
internal suspend fun Database.swapMergedEntryOwnData(profileId: Long, previousMainId: Long, mainId: Long) {
    if (previousMainId == mainId) return
    val previous = entriesQueries.getEntryById(previousMainId, profileId, EntryMapper::mapEntry).awaitAsOneOrNull()
    val main = entriesQueries.getEntryById(mainId, profileId, EntryMapper::mapEntry).awaitAsOneOrNull()
    if (previous == null || main == null) return
    val previousMode = entry_update_modesQueries.getByEntryId(previousMainId).awaitAsOneOrNull()
    val mainMode = entry_update_modesQueries.getByEntryId(mainId).awaitAsOneOrNull()
    entriesQueries.setMergedEntryOwnData(
        displayName = previous.displayName,
        notes = previous.notes,
        chapterFlags = previous.chapterFlags,
        libraryPinned = if (previous.libraryPinned) 1L else 0L,
        entryId = mainId,
        profileId = profileId,
    )
    entriesQueries.setMergedEntryOwnData(
        displayName = main.displayName,
        notes = main.notes,
        chapterFlags = main.chapterFlags,
        libraryPinned = if (main.libraryPinned) 1L else 0L,
        entryId = previousMainId,
        profileId = profileId,
    )
    setUpdateMode(mainId, previousMode)
    setUpdateMode(previousMainId, mainMode)
}

private suspend fun Database.setUpdateMode(entryId: Long, mode: String?) {
    if (mode == null) {
        entry_update_modesQueries.delete(entryId)
    } else {
        entry_update_modesQueries.upsert(entryId, mode)
    }
}
