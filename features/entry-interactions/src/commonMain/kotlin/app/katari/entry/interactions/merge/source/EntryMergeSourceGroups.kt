package app.katari.entry.interactions.merge.source

import app.katari.entry.interactions.merge.host.EntryMergeMembershipSnapshot
import app.katari.entry.interactions.merge.host.EntryMergeProfileHost
import tachiyomi.domain.entry.model.Entry

/**
 * The merge of an entry merged by its source. The root and every member its source listed last are locked; the
 * other members were added by a user, or are [unlisted] ones the source stopped listing.
 */
internal data class EntryMergeSourceGroup(
    val root: Entry,
    /** The root's merge, or null while the root holds no members. */
    val membership: EntryMergeMembershipSnapshot?,
    val listing: List<Long>,
    /** Members the source listed before and lists no longer, which stay until a user removes them. */
    val unlisted: Set<Long>,
) {
    val memberIds: List<Long> = membership?.orderedEntryIds ?: listOf(root.id)

    val lockedIds: Set<Long> = memberIds.filterTo(mutableSetOf()) { it == root.id || it in listing }
}

/** The source group [entry] belongs to, as its root or as a member of the root's merge; null for any other entry. */
internal suspend fun EntryMergeProfileHost.sourceGroupOf(
    entry: Entry,
    membership: EntryMergeMembershipSnapshot?,
): EntryMergeSourceGroup? {
    val root = when {
        entry.mergedBySource -> entry
        membership == null -> return null
        else -> entries(listOf(membership.targetEntryId)).singleOrNull()?.takeIf(Entry::mergedBySource) ?: return null
    }
    return EntryMergeSourceGroup(
        root = root,
        membership = membership?.takeIf { it.targetEntryId == root.id },
        listing = if (root.id > 0L) sourceListing(root.id) else emptyList(),
        unlisted = if (root.id > 0L) sourceUnlisted(root.id) else emptySet(),
    )
}

/** The merged entry whose source locked [entryId] into [membership]; null when a user added it there. */
internal suspend fun EntryMergeProfileHost.lockingRoot(
    membership: EntryMergeMembershipSnapshot,
    entryId: Long,
): Entry? {
    val target = entries(listOf(membership.targetEntryId)).singleOrNull() ?: return null
    return target.takeIf { it.mergedBySource && entryId in sourceListing(it.id) }
}

/** The merged entries whose sources locked those of [entryIds] into their merges, by the locked entry's id. */
internal suspend fun EntryMergeProfileHost.lockingRoots(entryIds: Set<Long>): Map<Long, Entry> {
    val held = memberships()
        .filter { membership -> membership.orderedEntryIds.any { it in entryIds && it != membership.targetEntryId } }
        .associateBy(EntryMergeMembershipSnapshot::targetEntryId)
    val roots = entries(held.keys.toList()).filter(Entry::mergedBySource)
    return buildMap {
        roots.forEach { root ->
            val memberIds = held.getValue(root.id).orderedEntryIds
            sourceListing(root.id).filter { it in entryIds && it in memberIds }.forEach { put(it, root) }
        }
    }
}

/**
 * The order of a source group's merge after its source listed [listed]: the root first, members a user added where
 * they were, [unlinked] members gone, and the [claimed] members in source order in the places locked members hold. A
 * newly listed member goes right after the listed member before it.
 */
internal fun sourceGroupOrder(
    current: List<Long>,
    rootId: Long,
    listed: List<Long>,
    claimed: Set<Long>,
    unlinked: Set<Long>,
): List<Long> {
    val lockedInOrder = listed.filter(claimed::contains)
    val order = current.filterTo(mutableListOf()) { it != rootId && it !in unlinked }
    order.add(0, rootId)
    lockedInOrder.forEachIndexed { index, entryId ->
        if (entryId in order) return@forEachIndexed
        val previous = lockedInOrder.subList(0, index).lastOrNull(order::contains)
        order.add(if (previous == null) 1 else order.indexOf(previous) + 1, entryId)
    }
    order.indices.filter {
        order[it] in claimed
    }.zip(lockedInOrder).forEach { (slot, entryId) -> order[slot] = entryId }
    return order
}
