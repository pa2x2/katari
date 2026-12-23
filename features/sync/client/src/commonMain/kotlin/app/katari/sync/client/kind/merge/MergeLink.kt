package app.katari.sync.client.kind.merge

import app.katari.sync.protocol.clock.HybridTimestamp

/** The place one title has in a merge, by local IDs: from its record, or from its row for a place that never syncs. */
internal class MergeLink(
    val entryId: Long,
    val targetId: Long,
    val position: Long,
    /** When the title was put into the merge. */
    val at: HybridTimestamp,
    /** When the title was last moved within the merge. */
    val movedAt: HybridTimestamp,
    /** The title's record key, which orders links alike on every device where nothing else tells them apart. */
    val key: String,
    /** Whether the merged entry's source gave the place, whose number counts for nothing beside the person's titles. */
    val givenBySource: Boolean,
)

/**
 * The merges [links] make: the members of each by merged entry, in order, with their positions.
 *
 * Every title's place is an edit of its own, and devices that edited one merge while apart leave links no single
 * device made together. All of them count, and every device makes the same merges of the same links:
 * - A link to a title that is itself in another merge leads on to that merge, as when one device made another title
 *   the main one while a second added a title to the merge under the old one. Links that lead round in a circle, as
 *   when two devices merge the same titles under different main ones, end at the target of the newest.
 * - A link to a title in no merge puts that title first in one, unless it left its merge ([left]) after the link was
 *   made: then the merge the link meant is gone, and the link with it.
 * - Titles that want one position go one after the other, the one moved there last first.
 * - The titles a source gave their places fill the positions the person's leave free, in the source's order.
 *
 * A title alone is no merge.
 */
internal fun mergesOf(links: Collection<MergeLink>, left: Map<Long, HybridTimestamp>): Map<Long, List<MergePlace>> {
    val linked = links.mapTo(HashSet()) { it.entryId }
    val held = links
        .filter { it.targetId in linked || left[it.targetId].let { leftAt -> leftAt == null || leftAt < it.at } }
        .associateBy { it.entryId }
    return held.values
        .groupBy { mergedEntryOf(it.entryId, held) }
        .mapValues { (targetId, members) -> placed(members, targetId.takeUnless { it in held }) }
        .filterValues { it.size > 1 }
}

internal data class MergePlace(val entryId: Long, val position: Long)

private fun mergedEntryOf(entryId: Long, held: Map<Long, MergeLink>): Long {
    val path = LinkedHashSet<Long>()
    var reached = entryId
    while (path.add(reached)) reached = held[reached]?.targetId ?: return reached
    return path.dropWhile { it != reached }.map(held::getValue)
        .maxWith(compareBy({ it.at }, { it.key }))
        .targetId
}

private fun placed(members: List<MergeLink>, unlinkedTarget: Long?): List<MergePlace> {
    val (given, own) = members.partition { it.givenBySource }
    val filling = ArrayDeque(listOfNotNull(unlinkedTarget) + given.sortedBy { it.position }.map { it.entryId })
    val places = ArrayList<MergePlace>()
    fun place(entryId: Long, position: Long) {
        val next = places.lastOrNull()?.let { it.position + 1 } ?: 0
        places += MergePlace(entryId, maxOf(position, next))
    }
    own.sortedWith(compareBy<MergeLink> { it.position }.thenByDescending { it.movedAt }.thenBy { it.key })
        .forEach { link ->
            while (places.size < link.position && filling.isNotEmpty()) place(filling.removeFirst(), 0)
            place(link.entryId, link.position)
        }
    filling.forEach { place(it, 0) }
    return places
}
