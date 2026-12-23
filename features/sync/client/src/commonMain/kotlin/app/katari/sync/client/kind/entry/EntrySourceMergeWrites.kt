package app.katari.sync.client.kind.entry

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.LocalWrites

/**
 * Makes [entryId] the merged entry another device's refresh found, with [listedIds] as its source listed them, unless
 * this device has stored chapters or listed titles for it already, from its own refreshes or an earlier record. In the
 * Library it holds each title listed here that no merge here holds yet, in the source's order after itself, as adding
 * it to the Library here would; the next refresh here decides from then on. That holds whenever its record arrives
 * in the Library, so a record of it from outside the Library, which listed its titles and left them out, doesn't keep
 * them out once it joins. These places are the source's, which never sync (`sync_local_rows.mergeMemberRows`).
 */
internal suspend fun LocalWrites.applySourceMerge(
    profileId: Long,
    entryId: Long,
    favorite: Boolean,
    listedIds: List<Long>,
) {
    val queries = database.sync_applyQueries
    if (!queries.entryHoldsChildren(entryId).awaitAsOne()) {
        queries.markMergedBySource(entryId)
        listedIds.filter { it != entryId }.distinct().forEachIndexed { index, listedId ->
            queries.insertSourceListing(profileId, entryId, listedId, index.toLong())
        }
    }
    if (!favorite) return
    val listed = database.sync_local_rowsQueries.sourceListing(profileId, entryId).awaitAsList()
    if (listed.isEmpty()) return
    val rootPlace = mergePlace(profileId, entryId)
    if (rootPlace != null && rootPlace.target_entry_id != entryId) return
    if (rootPlace == null) placeMember(profileId, entryId, entryId, 0)
    listed.forEachIndexed { index, listedId ->
        // A title another merge holds stays there, as the source's refresh leaves it
        if (mergePlace(profileId, listedId) == null) placeMember(profileId, entryId, listedId, index + 1L)
    }
}

/** Puts [entryId] at [position] of [targetId]'s merge, moving the members from there on one place on. */
private suspend fun LocalWrites.placeMember(profileId: Long, targetId: Long, entryId: Long, position: Long) {
    val queries = database.sync_applyQueries
    if (queries.mergeMemberAt(profileId, targetId, position).awaitAsOneOrNull() != null) {
        queries.freeMergePosition(profileId, targetId, position).await()
    }
    database.merged_entriesQueries.insert(profileId, targetId, entryId, position)
}

private suspend fun LocalWrites.mergePlace(profileId: Long, entryId: Long) =
    database.sync_local_rowsQueries.mergeMemberRows(profileId, listOf(entryId)).awaitAsOneOrNull()
