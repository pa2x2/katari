package app.katari.entry.interactions.child

import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.mergedMembersForDisplay
import tachiyomi.domain.entry.service.versionedForReading

internal class DefaultEntryChildListFeature(
    private val types: EntryChildListTypes,
    private val childList: EntryChildListInteraction,
    private val childProgress: EntryChildProgressInteraction,
    private val missingChildGap: EntryMissingChildGapInteraction,
) : EntryChildListFeature {
    override fun isApplicable(type: EntryType): Boolean = type in types.childList

    override fun readingOrder(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): EntryChildOrderResult {
        if (entry.type !in types.childList) return EntryChildOrderResult.Inapplicable(entry.type)
        return EntryChildOrderResult.Available(childList.sortedForReading(entry, chapters, memberIds, reading))
    }

    override fun displayOrder(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): EntryChildOrderResult {
        if (entry.type !in types.childList) return EntryChildOrderResult.Inapplicable(entry.type)
        return EntryChildOrderResult.Available(childList.sortedForDisplay(entry, chapters, memberIds, reading))
    }

    override fun firstReadingChild(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): EntryFirstChildResult {
        if (entry.type !in types.childList) return EntryFirstChildResult.Inapplicable(entry.type)
        return EntryFirstChildResult.Available(
            childList.sortedForReading(entry, chapters, memberIds, reading).firstOrNull(),
        )
    }

    override fun displayList(request: EntryChildListRequest): EntryChildListResult {
        if (request.entry.type !in types.childList) return EntryChildListResult.Inapplicable(request.entry.type)
        val display = if (request.entry.type in types.missingGap) {
            missingChildGap.buildDisplayList(request)
        } else {
            buildDefaultDisplayList(request)
        }
        val rows = display.rows.withOtherVersions(request).withChapterGroupHeaders(request)
        return EntryChildListResult.Available(display.copy(rows = rows))
    }

    override fun progressLabels(request: EntryChildProgressRequest): EntryChildProgressResult {
        if (request.entry.type !in types.progress) return EntryChildProgressResult.Inapplicable(request.entry.type)
        return EntryChildProgressResult.Available(childProgress.progressLabels(request))
    }

    private fun buildDefaultDisplayList(request: EntryChildListRequest): EntryChildListDisplay {
        val sortedChildren = childList.sortedForDisplay(
            request.entry,
            request.chapters,
            request.memberIds,
            request.reading,
        )
        val rows: List<EntryChildListRow> = if (request.memberIds.size <= 1 ||
            request.reading.kind == MergeKind.VERSIONS
        ) {
            sortedChildren.map(EntryChildListRow::Child)
        } else {
            buildList<EntryChildListRow> {
                request.entry.mergedMembersForDisplay(request.memberIds).forEach { memberId ->
                    val memberChildren = sortedChildren.filter { it.entryId == memberId }
                    if (!request.listsMember(memberId, memberChildren)) return@forEach
                    add(
                        EntryChildListRow.MemberHeader(
                            entryId = memberId,
                            title = request.memberTitleById[memberId].orEmpty().ifBlank { request.fallbackTitle },
                        ),
                    )
                    addAll(memberChildren.map(EntryChildListRow::Child))
                }
            }
        }
        return EntryChildListDisplay(rows = rows, aggregateMissingCount = 0)
    }
}

/** In a versions merge, [this] rows with each chapter carrying the other titles' copies its row unfolds. */
private fun List<EntryChildListRow>.withOtherVersions(request: EntryChildListRequest): List<EntryChildListRow> {
    if (request.reading.kind != MergeKind.VERSIONS) return this
    val versionsByShownId = request.chapters
        .versionedForReading(request.entry, request.memberIds, request.reading)
        .associate { it.shown.id to it.versions.drop(1) }
    return map { row ->
        if (row is EntryChildListRow.Child) {
            row.copy(
                otherVersions = versionsByShownId[row.chapter.id].orEmpty(),
            )
        } else {
            row
        }
    }
}

/** The types each Child List capability applies to, read from the providers the type modules contribute. */
internal class EntryChildListTypes(
    val childList: Set<EntryType>,
    val progress: Set<EntryType>,
    val missingGap: Set<EntryType>,
)
