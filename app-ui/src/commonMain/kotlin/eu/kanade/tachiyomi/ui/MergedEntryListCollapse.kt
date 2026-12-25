package eu.kanade.tachiyomi.ui

import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import app.katari.entry.interactions.merge.EntryMergeSubject

/**
 * Keeps the first (and therefore newest, for Updates and History) record for each merged entry.
 *
 * A differing actual and visible ID identifies a merged group. Repeated records whose actual and
 * visible IDs match are preserved because they can be distinct children of an unmerged entry.
 */
internal inline fun <T> Iterable<T>.collapseByVisibleEntry(
    actualEntryId: (T) -> Long,
    visibleEntryId: (T) -> Long,
): List<T> {
    val records = toList()
    val mergedEntryIds = records
        .filter { actualEntryId(it) != visibleEntryId(it) }
        .mapTo(mutableSetOf(), visibleEntryId)
    val seen = mutableSetOf<Long>()
    return records.filterTo(mutableListOf()) {
        val visibleId = visibleEntryId(it)
        visibleId !in mergedEntryIds || seen.add(visibleId)
    }
}

/**
 * How many rows would join a list if the records it leaves out came back: each is its entry in [entryIds], and a merged
 * entry the list shows already, one of [shownEntryIds], gets no second row.
 */
internal suspend fun EntryMergeNavigationFeature.countRowsLeftOut(
    profileId: Long,
    entryIds: List<Long>,
    shownEntryIds: Set<Long>,
): Int {
    val visibleEntryIds = entryIds.distinct().associateWith { entryId ->
        resolveNavigation(EntryMergeSubject(profileId, entryId)).visibleEntryId
    }
    return entryIds
        .collapseByVisibleEntry(actualEntryId = { it }, visibleEntryId = visibleEntryIds::getValue)
        .count { visibleEntryIds.getValue(it) !in shownEntryIds }
}
