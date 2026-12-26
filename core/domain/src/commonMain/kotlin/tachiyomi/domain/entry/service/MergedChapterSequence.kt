package tachiyomi.domain.entry.service

import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.library.service.groupedByMergedMember

/**
 * The members' chapter lists, given in stored merge order, as one list in that order with each member's chapters in
 * [entry]'s sort, group by group. The member order stays the stored one, which the defaults below read back from such a list; screens
 * that show a merge sort it for display with its member IDs.
 */
fun Iterable<List<EntryChapter>>.mergedByMember(entry: Entry): List<EntryChapter> {
    val chapterLists = toList()
    return chapterLists.flatten().sortedByMemberAndGroup(
        memberIds = chapterLists.mapNotNull { it.firstOrNull()?.entryId },
        comparator = getChapterSort(entry),
        descending = entry.sortDescending(),
    )
}

/*
 * A merge a user made is shown in the order they arranged it, and when its title sorts newest first it is read from the
 * bottom up. A merge its source supplies can't be rearranged, so it is stored in reading order, oldest first, and shown
 * in the title's sort direction instead; it is read from its first member under either direction.
 */

/** Whether [this] merged entry shows its members in the reverse of their stored order. */
val Entry.showsMergedMembersReversed: Boolean
    get() = mergedBySource && sortDescending()

/** [memberIds], given in stored merge order, in the order [this] merged entry shows them. */
fun Entry.mergedMembersForDisplay(memberIds: List<Long>): List<Long> =
    if (showsMergedMembersReversed) memberIds.asReversed() else memberIds

private fun Entry.mergedMembersForReading(memberIds: List<Long>): List<Long> =
    if (!mergedBySource && sortDescending()) memberIds.asReversed() else memberIds

/**
 * [this] chapters in the order the chapter list shows them: one per chapter in a versions merge, else title by title.
 * [complete] is every chapter the titles have, when [this] leaves some out, so hiding chapters moves none of the rest.
 */
fun List<EntryChapter>.sortedForMergedDisplay(
    entry: Entry,
    reading: MergedReading,
    mergedEntryIds: List<Long> = map(EntryChapter::entryId).distinct(),
    complete: List<EntryChapter> = this,
): List<EntryChapter> {
    return when (reading.kind) {
        MergeKind.VERSIONS -> versionedForDisplay(entry, mergedEntryIds, reading, complete).map(VersionedChapter::shown)
        MergeKind.PARTS -> sortedByMemberAndGroup(
            memberIds = entry.mergedMembersForDisplay(mergedEntryIds),
            comparator = getChapterSort(entry),
            descending = entry.sortDescending(),
            complete = complete,
        )
    }
}

/**
 * [this] chapters in the order they are read, oldest first: a versions merge reads each chapter once
 * ([versionedForReading]); parts are read title by title, each chapter in one language ([inOneLanguageEach]).
 * [complete] is every chapter the titles have, when [this] leaves some out, so leaving out the copy that would be read
 * brings no other language's in.
 */
fun List<EntryChapter>.sortedForReading(
    entry: Entry,
    reading: MergedReading,
    mergedEntryIds: List<Long> = map(EntryChapter::entryId).distinct(),
    complete: List<EntryChapter> = this,
): List<EntryChapter> {
    return when (reading.kind) {
        MergeKind.VERSIONS -> versionedForReading(entry, mergedEntryIds, reading).map(VersionedChapter::shown)
        MergeKind.PARTS -> {
            val read = complete.sortedByMemberAndGroup(
                memberIds = entry.mergedMembersForReading(mergedEntryIds),
                comparator = getChapterSort(entry, sortDescending = false),
                descending = false,
            ).inOneLanguageEach(reading.language)
            if (complete === this) return read
            val ids = mapTo(hashSetOf(), EntryChapter::id)
            read.filter { it.id in ids }
        }
    }
}

private fun List<EntryChapter>.sortedByMemberAndGroup(
    memberIds: List<Long>,
    comparator: (EntryChapter, EntryChapter) -> Int,
    descending: Boolean,
    complete: List<EntryChapter> = this,
): List<EntryChapter> {
    val chapterComparator = Comparator(comparator)
    if (memberIds.size <= 1) return sortedByGroup(chapterComparator, descending, complete)
    val completeByMember = complete.groupBy(EntryChapter::entryId)
    return groupedByMergedMember(memberIds).flatMap { (memberId, chapters) ->
        chapters.sortedByGroup(chapterComparator, descending, completeByMember.getValue(memberId))
    }
}

fun List<EntryChapter>.groupedByMergedMember(
    mergedEntryIds: List<Long> = map(EntryChapter::entryId).distinct(),
): List<Pair<Long, List<EntryChapter>>> {
    return groupedByMergedMember(
        mergedIds = mergedEntryIds,
        idSelector = EntryChapter::entryId,
    )
}

/**
 * [this] chapters with one copy of each number per title and every one without a number, as a viewer set to skip
 * duplicates reads them: [current] itself, else the copy from the same scanlators, else the first of those sharing the
 * most scanlators with it.
 */
fun List<EntryChapter>.withoutDuplicateNumbers(current: EntryChapter): List<EntryChapter> =
    groupBy(EntryChapter::copyKey).values.map { copies ->
        copies.find { it.id == current.id }
            ?: copies.find { it.scanlators == current.scanlators }
            ?: copies.maxBy { copy -> copy.scanlators.count(current.scanlators::contains) }
    }
