package tachiyomi.domain.entry.service

import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.EntryChapter

/**
 * The sections one entry's [chapters] are listed and read in, so numbering that restarts in each volume never
 * interleaves. Groups follow their declared position. A chapter in no group goes before the first group whose earliest
 * chapter the source lists after it, so chapters published between two volumes stay between them, as a section of
 * their own.
 *
 * [chapters] are all the entry has: sections taken from a filtered list would move as its chapters are hidden.
 */
private class ChapterGroupOrder(chapters: List<EntryChapter>) {
    private class Group(val key: String, val earliestSourceOrder: Long)

    private val groups = chapters
        .filter { it.groupKey != null }
        .groupBy { it.groupKey!! }
        .entries
        .sortedBy { (_, inGroup) -> inGroup.first().groupPosition ?: Int.MAX_VALUE }
        // Sources list newest first, so the earliest chapter has the highest source order
        .map { (key, inGroup) -> Group(key, inGroup.maxOf(EntryChapter::sourceOrder)) }
    private val indexByKey = groups.withIndex().associate { (index, group) -> group.key to index }

    /** Where [chapter]'s section comes in reading order; chapters of one section share it. */
    fun rankOf(chapter: EntryChapter): Int {
        chapter.groupKey?.let { return 2 * (indexByKey[it] ?: groups.size) + 1 }
        return 2 * groupsBefore(chapter)
    }

    fun sectionOf(chapter: EntryChapter): ChapterGroupId = ChapterGroupId(
        entryId = chapter.entryId,
        groupKey = chapter.groupKey,
        afterGroupKey = if (chapter.groupKey == null) groups.getOrNull(groupsBefore(chapter) - 1)?.key else null,
    )

    private fun groupsBefore(ungrouped: EntryChapter): Int =
        groups.indexOfFirst { it.earliestSourceOrder < ungrouped.sourceOrder }.takeIf { it >= 0 } ?: groups.size
}

/**
 * [this] chapters of one entry sorted by [comparator] within their sections, the sections reversed when [descending].
 * [complete] is every chapter the entry has, when [this] leaves some out.
 */
fun List<EntryChapter>.sortedByGroup(
    comparator: Comparator<EntryChapter>,
    descending: Boolean,
    complete: List<EntryChapter> = this,
): List<EntryChapter> {
    val sections = inSections(complete)
    return (if (descending) sections.asReversed() else sections).flatMap { it.sortedWith(comparator) }
}

/** [this] chapters of one entry, apart by their section among [complete], in reading order. */
internal fun List<EntryChapter>.inSections(complete: List<EntryChapter> = this): List<List<EntryChapter>> {
    val order = ChapterGroupOrder(complete)
    return groupBy(order::rankOf).entries.sortedBy { it.key }.map { it.value }
}

/** The section each of [this] chapters is listed in, by chapter ID; [this] is every chapter its entries have. */
fun List<EntryChapter>.chapterSections(): Map<Long, ChapterGroupId> =
    groupBy(EntryChapter::entryId).values.flatMap { chapters ->
        val order = ChapterGroupOrder(chapters)
        chapters.map { it.id to order.sectionOf(it) }
    }.toMap()

/** [this] chapters of one entry in the order its source lists them for reading, oldest first, group by group. */
fun List<EntryChapter>.sortedInSourceOrder(): List<EntryChapter> =
    sortedByGroup(compareByDescending(EntryChapter::sourceOrder), descending = false)
