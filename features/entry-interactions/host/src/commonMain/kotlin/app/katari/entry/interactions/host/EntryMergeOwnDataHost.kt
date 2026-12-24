package app.katari.entry.interactions.host

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.entry.interactions.merge.host.EntryMergeMembershipSnapshot
import tachiyomi.data.Database
import tachiyomi.data.entry.EntryMapper
import tachiyomi.domain.entry.model.Entry

/**
 * Settles who holds which own data as [previous] becomes [next], or is split when that is null, and returns the title
 * [next]'s main title has swapped its own with ([EntryMergeMembershipSnapshot.swappedEntryId]).
 *
 * A merged entry keeps its name, notes, chapter list settings, pin and automatic work on its main title. They belong to
 * the title that was the main one first, its owner: another main title swaps its own for them, and gets its own back
 * when it stops being the main one. An owner that leaves takes them along, and the titles that go on without it get a
 * copy, except where their main title has a name or notes of its own.
 *
 * [replacements] are entries a migration put in the place of others, which hold their data already.
 */
internal suspend fun Database.handOverMergedEntryOwnData(
    previous: EntryMergeMembershipSnapshot,
    next: EntryMergeMembershipSnapshot?,
    replacements: Map<Long, Long> = emptyMap(),
): Long? {
    val profileId = previous.profileId
    val previousMainId = previous.targetEntryId.let { replacements[it] ?: it }
    val owner = previous.swappedEntryId?.let { replacements[it] ?: it } ?: previousMainId
    val mainId = next?.targetEntryId
    val ownerStays = next != null && owner in next.orderedEntryIds
    if (ownerStays && mainId == previousMainId) return owner.takeIf { it != mainId }

    swapOwnData(profileId, previousMainId, owner)
    if (mainId == null || mainId == owner) return null
    if (ownerStays) {
        swapOwnData(profileId, owner, mainId)
        return owner
    }
    copyOwnData(profileId, fromId = owner, toId = mainId)
    return null
}

private suspend fun Database.swapOwnData(profileId: Long, firstId: Long, secondId: Long) {
    if (firstId == secondId) return
    val first = ownData(profileId, firstId) ?: return
    val second = ownData(profileId, secondId) ?: return
    setOwnData(profileId, firstId, second)
    setOwnData(profileId, secondId, first)
}

private suspend fun Database.copyOwnData(profileId: Long, fromId: Long, toId: Long) {
    val from = ownData(profileId, fromId) ?: return
    val to = ownData(profileId, toId) ?: return
    setOwnData(
        profileId,
        toId,
        from.copy(
            displayName = to.displayName ?: from.displayName,
            notes = to.notes.ifBlank { from.notes },
        ),
    )
}

/** What a merged entry keeps on its main title. */
private data class OwnData(
    val displayName: String?,
    val notes: String,
    val chapterFlags: Long,
    val libraryPinned: Boolean,
    val updateMode: String?,
    /** What it chose for its new chapters, as (action, mode) pairs. */
    val newChapterModes: List<Pair<String, String>>,
)

private suspend fun Database.ownData(profileId: Long, entryId: Long): OwnData? {
    val entry: Entry = entriesQueries.getEntryById(entryId, profileId, EntryMapper::mapEntry).awaitAsOneOrNull()
        ?: return null
    return OwnData(
        displayName = entry.displayName,
        notes = entry.notes,
        chapterFlags = entry.chapterFlags,
        libraryPinned = entry.libraryPinned,
        updateMode = entry_update_modesQueries.getByEntryId(entryId).awaitAsOneOrNull(),
        newChapterModes = entry_new_chapter_modesQueries.getByEntryId(entryId, ::Pair).awaitAsList(),
    )
}

private suspend fun Database.setOwnData(profileId: Long, entryId: Long, data: OwnData) {
    entriesQueries.setMergedEntryOwnData(
        displayName = data.displayName,
        notes = data.notes,
        chapterFlags = data.chapterFlags,
        libraryPinned = if (data.libraryPinned) 1L else 0L,
        entryId = entryId,
        profileId = profileId,
    )
    if (data.updateMode == null) {
        entry_update_modesQueries.delete(entryId)
    } else {
        entry_update_modesQueries.upsert(entryId, data.updateMode)
    }
    entry_new_chapter_modesQueries.deleteByEntryId(entryId)
    data.newChapterModes.forEach { (action, mode) -> entry_new_chapter_modesQueries.upsert(entryId, action, mode) }
}
