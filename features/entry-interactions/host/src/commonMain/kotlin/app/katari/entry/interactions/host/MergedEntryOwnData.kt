package app.katari.entry.interactions.host

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import tachiyomi.data.Database
import tachiyomi.data.entry.EntryMapper

/**
 * Swaps what a merged entry keeps on its main title (its name, notes, chapter sort and filters, library pin, update
 * mode and what it chose for its new chapters) between [previousMainId] and [mainId] when another title becomes the
 * main one, so the merged entry keeps them and the previous main title gets back what the new one held on its own. Picking the previous title again swaps them
 * back, and nothing is lost either way.
 */
internal suspend fun Database.swapMergedEntryOwnData(profileId: Long, previousMainId: Long, mainId: Long) {
    if (previousMainId == mainId) return
    val previous = entriesQueries.getEntryById(previousMainId, profileId, EntryMapper::mapEntry).awaitAsOneOrNull()
    val main = entriesQueries.getEntryById(mainId, profileId, EntryMapper::mapEntry).awaitAsOneOrNull()
    if (previous == null || main == null) return
    val previousMode = entry_update_modesQueries.getByEntryId(previousMainId).awaitAsOneOrNull()
    val mainMode = entry_update_modesQueries.getByEntryId(mainId).awaitAsOneOrNull()
    val previousNewChapterModes = entry_new_chapter_modesQueries.getByEntryId(previousMainId, ::Pair).awaitAsList()
    val mainNewChapterModes = entry_new_chapter_modesQueries.getByEntryId(mainId, ::Pair).awaitAsList()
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
    setNewChapterModes(mainId, previousNewChapterModes)
    setNewChapterModes(previousMainId, mainNewChapterModes)
}

private suspend fun Database.setUpdateMode(entryId: Long, mode: String?) {
    if (mode == null) {
        entry_update_modesQueries.delete(entryId)
    } else {
        entry_update_modesQueries.upsert(entryId, mode)
    }
}

/** [modes] as (action, mode) pairs. */
private suspend fun Database.setNewChapterModes(entryId: Long, modes: List<Pair<String, String>>) {
    entry_new_chapter_modesQueries.deleteByEntryId(entryId)
    modes.forEach { (action, mode) -> entry_new_chapter_modesQueries.upsert(entryId, action, mode) }
}
