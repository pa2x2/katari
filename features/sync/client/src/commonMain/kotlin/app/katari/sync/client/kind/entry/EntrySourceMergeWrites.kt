package app.katari.sync.client.kind.entry

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.LocalWrites

/**
 * Makes [entryId] the merged entry another device's refresh found, with [listedIds] as its source listed them, unless
 * this device has stored chapters or listed titles of its own for it. In the Library it holds each listed title no merge
 * here holds yet, in the source's order after itself, as its refresh would; the next refresh here decides from then on.
 * These places are the source's, which never sync (`sync_local_rows.mergeMemberRow`).
 */
internal suspend fun LocalWrites.applySourceMerge(
    profileId: Long,
    entryId: Long,
    favorite: Boolean,
    listedIds: List<Long>,
) {
    val queries = database.sync_applyQueries
    if (queries.entryHoldsChildren(entryId).awaitAsOne()) return
    val listed = listedIds.filter { it != entryId }.distinct()
    queries.markMergedBySource(entryId)
    listed.forEachIndexed { index, listedId ->
        queries.insertSourceListing(profileId, entryId, listedId, index.toLong())
    }
    if (!favorite) return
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
    queries.insertMergeMember(profileId, targetId, entryId, position)
}

private suspend fun LocalWrites.mergePlace(profileId: Long, entryId: Long) =
    database.sync_local_rowsQueries.mergeMemberRow(profileId, entryId).awaitAsOneOrNull()
