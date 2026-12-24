package app.katari.sync.client.kind.merge

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.Standing
import app.katari.sync.client.apply.standing
import app.katari.sync.client.payload.Stamped
import app.katari.sync.client.record.LocalRef
import app.katari.sync.data.MergeMemberRows
import app.katari.sync.protocol.clock.HybridTimestamp
import tachiyomi.data.Database
import tachiyomi.data.query.chunkedForSqlQuery

/**
 * Writes the merges here as [MergeMemberKind]'s records and the places that never sync make them ([mergesOf]).
 *
 * Places that never sync are those a source gave and those of titles no record names, such as local-source ones. A
 * place a source gave stays whatever the title's record says, unless that puts the title in another merge, as a refresh
 * of the source leaves it there. A title whose record names one that isn't here keeps the place it has.
 */
internal suspend fun LocalWrites.arrangeMerges() {
    val rows = database.mergeRows()
    val records = database.sync_recordsQueries.kindPageAfter(MergeMemberKind.name, 0, Long.MAX_VALUE).awaitAsList()
        .filterNot { it.deleted }
        .map { it.record_key to MergeMemberKind.decode(it.payload) }
    val titles = database.titles(
        records.flatMapTo(HashSet()) { (_, it) -> listOfNotNull(it.memberKey, it.target.value, it.swappedWith.value) },
    )

    val left = HashMap<Long, HybridTimestamp>()
    val links = HashMap<Long, MergeLink>()
    val recordKeys = HashMap<Long, String>()
    val swapped = HashMap<Long, Long?>()
    records.forEach { (recordKey, payload) ->
        val title = titles[payload.memberKey] ?: return@forEach
        if (payload.removed.value) {
            // The record of a title this one replaced says only that the old one left
            if (!title.replaced) left[title.entryId] = payload.removed.at
            return@forEach
        }
        val target = titles[payload.target.value]?.takeIf { it.profileId == title.profileId } ?: return@forEach
        val link = MergeLink(
            entryId = title.entryId,
            targetId = target.entryId,
            position = payload.position.value,
            at = maxOf(payload.target.at, payload.removed.at),
            movedAt = payload.position.at,
            key = payload.memberKey,
            givenBySource = false,
        )
        val other = links[link.entryId]
        if (other == null || compareValuesBy(link, other, { it.at }, { it.key }) > 0) {
            links[link.entryId] = link
            recordKeys[link.entryId] = recordKey
            swapped[link.entryId] = payload.swappedWith.value?.let { titles[it]?.entryId }
        }
    }
    left.forEach { (entryId, at) -> if (links[entryId]?.let { it.at < at } == true) links -= entryId }
    rows.forEach { row ->
        val link = links[row.entry_id]
        val stays = if (row.given_by_source) {
            link == null || link.targetId == row.target_entry_id
        } else {
            link == null && row.entry_id !in left
        }
        if (stays) links[row.entry_id] = row.link()
    }

    val profiles = rows.associate { it.target_entry_id to it.profile_id } +
        titles.values.associate { it.entryId to it.profileId }
    val current = rows.groupBy({ it.target_entry_id }) { MergePlace(it.entry_id, it.position) }
    val arranged = mergesOf(links.values, left)
    val currentlySwapped = rows.mapNotNull { row -> row.swapped_entry_id?.let { row.target_entry_id to it } }.toMap()
    // Records can't name a title that never syncs, so a main title swapped with one stays so
    val arrangedSwapped = arranged.mapNotNull { (targetId, places) ->
        val swappedId = swapped[targetId]
            ?: currentlySwapped[targetId]?.takeIf { targetId !in recordKeys || it !in recordKeys }
        if (swappedId == null || places.none { it.entryId == swappedId }) null else targetId to swappedId
    }.toMap()
    val changed = (current.keys + arranged.keys)
        .filter { current[it] != arranged[it] || currentlySwapped[it] != arrangedSwapped[it] }
    // All changed merges go before any is written, so no title and no position is taken twice on the way
    changed.forEach { database.merged_entriesQueries.deleteByTargetId(profiles.getValue(it), it) }
    changed.forEach { targetId ->
        arranged[targetId]?.forEach { (entryId, position) ->
            val profileId = profiles.getValue(targetId)
            database.merged_entriesQueries.insert(profileId, targetId, entryId, position)
            // Deleting the old row let its record go, without which an edit made here later would not sync
            recordKeys[entryId]?.let { database.attach(it, LocalRef.of(profileId, entryId)) }
        }
        arrangedSwapped[targetId]?.let {
            database.merged_entriesQueries.setSwapped(it, profiles.getValue(targetId), targetId)
        }
    }
}

private suspend fun Database.attach(recordKey: String, ref: LocalRef) {
    sync_recordsQueries.detachLocalRef(MergeMemberKind.name, ref.json, recordKey)
    sync_recordsQueries.setLocalRef(localRef = ref.json, recordKey = recordKey)
}

private fun MergeMemberRows.link() = MergeLink(
    entryId = entry_id,
    targetId = target_entry_id,
    position = position,
    at = Stamped.UNKNOWN_EDIT,
    movedAt = Stamped.UNKNOWN_EDIT,
    key = "",
    givenBySource = given_by_source,
)

private suspend fun Database.mergeRows() = merged_entriesQueries.getMembers().awaitAsList()
    .groupBy({ it.profile_id }) { it.entry_id }
    .flatMap { (profileId, entryIds) ->
        entryIds.chunkedForSqlQuery()
            .flatMap { sync_local_rowsQueries.mergeMemberRows(profileId, it).awaitAsList() }
    }
    .sortedBy { it.position }

/** A title as records name it; [replaced] when it took the place of the one named. */
private class Title(val entryId: Long, val profileId: Long, val replaced: Boolean)

/** The titles here that the entry records [keys] stand for, by key. */
private suspend fun Database.titles(keys: Set<String>): Map<String, Title> {
    val held = keys.chunkedForSqlQuery()
        .flatMap { sync_recordsQueries.liveRefsOf(it).awaitAsList() }
        .associate { it.record_key to it.local_ref }
    val replaced = (keys - held.keys).associateWith { (standing(it) as? Standing.Live)?.record?.local_ref }
    val ids = (held + replaced).mapNotNull { (key, ref) -> ref?.let { key to LocalRef(it).long(0) } }.toMap()
    val profiles = ids.values.distinct().chunkedForSqlQuery()
        .flatMap { sync_applyQueries.entryProfiles(it).awaitAsList() }
        .associate { it._id to it.profile_id }
    return ids.mapNotNull { (key, entryId) ->
        profiles[entryId]?.let { key to Title(entryId, it, replaced = key in replaced) }
    }.toMap()
}
