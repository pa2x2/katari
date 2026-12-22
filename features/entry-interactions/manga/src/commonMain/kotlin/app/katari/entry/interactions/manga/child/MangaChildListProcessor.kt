package app.katari.entry.interactions.manga.child

import app.katari.entry.interactions.child.EntryChildListDisplay
import app.katari.entry.interactions.child.EntryChildListRequest
import app.katari.entry.interactions.child.EntryChildListRow
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.EntryChildProgressRequest
import app.katari.entry.interactions.manga.state.hasPartialMangaProgress
import app.katari.entry.interactions.manga.state.pageCount
import app.katari.entry.interactions.manga.state.pageIndex
import app.katari.entry.interactions.runtime.EntryChildListProcessor
import app.katari.entry.interactions.runtime.EntryChildProgressProcessor
import app.katari.entry.interactions.runtime.EntryMissingChildGapProcessor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.service.ChapterNumbersHeldElsewhere
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.calculateChapterGap
import tachiyomi.domain.entry.service.chapterSections
import tachiyomi.domain.entry.service.mergedMembersForDisplay
import tachiyomi.domain.entry.service.missingChaptersCountByGroup
import tachiyomi.domain.entry.service.sortedForMergedDisplay
import tachiyomi.domain.entry.service.sortedForReading
import tachiyomi.i18n.*
import kotlin.math.floor

internal class MangaChildListProcessor(
    private val entryProgressRepository: EntryProgressRepository,
) : EntryChildListProcessor, EntryChildProgressProcessor, EntryMissingChildGapProcessor {

    override fun sortedForReading(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): List<EntryChapter> {
        return chapters.sortedForReading(entry, reading, memberIds)
    }

    override fun sortedForDisplay(request: EntryChildListRequest): List<EntryChapter> = with(request) {
        chapters.sortedForMergedDisplay(entry, reading, memberIds, allChapters)
    }

    override fun buildDisplayList(request: EntryChildListRequest): EntryChildListDisplay {
        val sortedChapters = sortedForDisplay(request)
        val rows = if (request.memberIds.size <= 1 || request.reading.kind == MergeKind.VERSIONS) {
            sortedChapters.withMissingChapterCounts(request, request.allChapters)
        } else {
            buildList {
                request.entry.mergedMembersForDisplay(request.memberIds).forEach { memberId ->
                    val memberChapters = sortedChapters.filter { it.entryId == memberId }
                    if (!request.listsMember(memberId, memberChapters)) return@forEach

                    add(
                        EntryChildListRow.MemberHeader(
                            entryId = memberId,
                            title = request.memberTitleById[memberId].orEmpty().ifBlank { request.fallbackTitle },
                        ),
                    )
                    val complete = request.allChapters.filter { it.entryId == memberId }
                    addAll(memberChapters.withMissingChapterCounts(request, complete))
                }
            }
        }
        return EntryChildListDisplay(
            rows = rows,
            aggregateMissingCount = if (request.includeMissingCounts) {
                // A versions merge misses only the numbers no title has
                (if (request.reading.kind == MergeKind.VERSIONS) sortedChapters else request.chapters)
                    .missingChaptersCountByGroup(request.allChapters)
            } else {
                0
            },
        )
    }

    override fun progressLabels(request: EntryChildProgressRequest): Flow<Map<Long, EntryChildProgressLabel>> {
        val stateFlows = request.memberIds
            .distinct()
            .map(entryProgressRepository::getByEntryIdAsFlow)
        if (stateFlows.isEmpty()) return flowOf(emptyMap())

        return combine(stateFlows) { statesByMember ->
            val progressByChapterId = statesByMember.flatMap { it }.associateBy { it.chapterId }
            request.chapters.mapNotNull { chapter ->
                if (chapter.read) return@mapNotNull null
                val progress = progressByChapterId[chapter.id] ?: return@mapNotNull null
                if (!progress.hasPartialMangaProgress) return@mapNotNull null
                chapter.id to EntryChildProgressLabel.Resource(
                    resource = MR.strings.chapter_progress,
                    args = listOf(progress.pageIndex + 1),
                    fraction = progress.pageCount.takeIf { it > 0L }
                        ?.let { ((progress.pageIndex + 1).toFloat() / it).coerceAtMost(1f) },
                )
            }.toMap()
        }
    }

    /** [complete] is every chapter the title has, the ones the filters hide included. */
    private fun List<EntryChapter>.withMissingChapterCounts(
        request: EntryChildListRequest,
        complete: List<EntryChapter>,
    ): List<EntryChildListRow> {
        if (!request.includeMissingCounts) {
            return map(EntryChildListRow::Child)
        }

        val sections = complete.chapterSections()
        val heldElsewhere = ChapterNumbersHeldElsewhere(complete)
        return buildList<EntryChildListRow> {
            for (index in this@withMissingChapterCounts.indices) {
                val before = this@withMissingChapterCounts.getOrNull(index - 1)
                val after = this@withMissingChapterCounts[index]
                missingCountRow(request.entry, before, after, sections, heldElsewhere)?.let(::add)
                add(EntryChildListRow.Child(after))
            }
        }
    }

    private fun missingCountRow(
        entry: Entry,
        before: EntryChapter?,
        after: EntryChapter,
        sections: Map<Long, ChapterGroupId>,
        heldElsewhere: ChapterNumbersHeldElsewhere,
    ): EntryChildListRow.MissingCount? {
        val (lowerChapter, higherChapter) = if (entry.sortDescending()) {
            after to before
        } else {
            before to after
        }
        if (higherChapter == null) return null
        // Numbering may restart in the next volume, so only neighbours within a section are compared
        if (lowerChapter != null && !sameSection(sections[lowerChapter.id], sections[higherChapter.id])) return null

        val missingCount = if (lowerChapter == null) {
            floor(higherChapter.chapterNumber)
                .toInt()
                .minus(1)
                .coerceAtLeast(0)
        } else {
            calculateChapterGap(higherChapter, lowerChapter)
        }
        if (missingCount <= 0) return null
        val lowerNumber = lowerChapter?.let { floor(it.chapterNumber) } ?: 0.0
        val higherNumber = floor(higherChapter.chapterNumber)
        val held = heldElsewhere.of(higherChapter).count { it > lowerNumber && it < higherNumber }
        return (missingCount - held)
            .takeIf { it > 0 }
            ?.let {
                EntryChildListRow.MissingCount(
                    id = "${lowerChapter?.id}-${higherChapter.id}",
                    count = it,
                )
            }
    }

    /** Sections of different titles of a versions merge are the same when neither title has groups. */
    private fun sameSection(one: ChapterGroupId?, other: ChapterGroupId?): Boolean =
        one?.groupKey == other?.groupKey && one?.afterGroupKey == other?.afterGroupKey
}
