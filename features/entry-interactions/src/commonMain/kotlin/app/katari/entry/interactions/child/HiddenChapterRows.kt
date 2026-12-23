package app.katari.entry.interactions.child

import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.chapterSections
import tachiyomi.domain.entry.service.numberKey
import tachiyomi.domain.entry.service.sortedForMergedDisplay
import tachiyomi.domain.entry.service.versionedForDisplay

/**
 * [this] rows with a count wherever the filters hide chapters of a section that lists others; a section they hide
 * whole has no header to stand under either. A chapter counts once however many copies of it are hidden, and not at all
 * while another copy is listed.
 */
internal fun List<EntryChildListRow>.withHiddenCounts(request: EntryChildListRequest): List<EntryChildListRow> {
    if (!request.includeGaps || request.chapters.size == request.allChapters.size) return this

    val before = mutableMapOf<Long, Int>()
    val after = mutableMapOf<Long, Int>()
    val sections = request.allChapters.chapterSections()
    val isVersions = request.reading.kind == MergeKind.VERSIONS

    // In a versions merge the volumes are one title's, and the chapters another fills in belong to none of them
    fun EntryChapter.sharesSectionWith(other: EntryChapter): Boolean = if (isVersions) {
        groupKey == null || other.groupKey == null || groupKey == other.groupKey
    } else {
        sections[id] == sections[other.id]
    }

    val places = request.chapterPlaces(listed = filterIsInstance<EntryChildListRow.Child>().map { it.chapter })
    var previous: EntryChapter? = null
    var hidden = mutableListOf<EntryChapter>()
    fun placeHidden(next: EntryChapter?) {
        val (withNext, others) = hidden.partition { next != null && it.sharesSectionWith(next) }
        if (next != null && withNext.isNotEmpty()) before[next.id] = withNext.size
        val withPrevious = previous?.let { listed -> others.count { it.sharesSectionWith(listed) } } ?: 0
        if (withPrevious > 0) after[previous!!.id] = withPrevious
        hidden = mutableListOf()
    }
    places.forEach { place ->
        when (place) {
            is ChapterPlace.Hidden -> hidden += place.chapter
            is ChapterPlace.Listed -> {
                placeHidden(next = place.chapter)
                previous = place.chapter
            }
        }
    }
    placeHidden(next = null)

    return flatMap { row ->
        if (row !is EntryChildListRow.Child) return@flatMap listOf(row)
        listOfNotNull(
            before[row.chapter.id]?.let { EntryChildListRow.HiddenCount("before-${row.chapter.id}", it) },
            row,
            after[row.chapter.id]?.let { EntryChildListRow.HiddenCount("after-${row.chapter.id}", it) },
        )
    }
}

private sealed interface ChapterPlace {
    val chapter: EntryChapter

    data class Listed(override val chapter: EntryChapter) : ChapterPlace
    data class Hidden(override val chapter: EntryChapter) : ChapterPlace
}

/** Every chapter in list order, as the [listed] one or, once, as one of which no copy is. */
private fun EntryChildListRequest.chapterPlaces(listed: List<EntryChapter>): List<ChapterPlace> {
    val listedById = listed.associateBy(EntryChapter::id)
    if (reading.kind == MergeKind.VERSIONS) {
        return allChapters.versionedForDisplay(entry, memberIds, reading).map { chapter ->
            chapter.versions.firstNotNullOfOrNull { listedById[it.id] }
                ?.let(ChapterPlace::Listed)
                ?: ChapterPlace.Hidden(chapter.shown)
        }
    }
    val counted = listed.mapTo(hashSetOf()) { it.copyKey }
    return allChapters.sortedForMergedDisplay(entry, reading, memberIds).mapNotNull { chapter ->
        when {
            chapter.id in listedById -> ChapterPlace.Listed(chapter)
            counted.add(chapter.copyKey) -> ChapterPlace.Hidden(chapter)
            else -> null
        }
    }
}

/** What the copies of a chapter within its title share; a chapter without a number has no copies. */
private val EntryChapter.copyKey: Any
    get() = if (isRecognizedNumber) entryId to numberKey else id
