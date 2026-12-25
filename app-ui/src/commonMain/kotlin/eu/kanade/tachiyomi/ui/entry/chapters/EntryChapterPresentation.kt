package eu.kanade.tachiyomi.ui.entry.chapters

import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.child.EntryChildListRequest
import app.katari.entry.interactions.child.EntryChildListResult
import app.katari.entry.interactions.child.EntryChildListRow
import app.katari.entry.interactions.child.EntryScanlatorFilterFeature
import app.katari.entry.interactions.child.EntryScanlatorFilterResult
import app.katari.entry.interactions.child.EntryScanlatorFilterStateResult
import eu.kanade.tachiyomi.source.entry.ChapterKind
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterGroup
import tachiyomi.domain.entry.model.EntryLanguages
import tachiyomi.domain.entry.model.isOpen
import tachiyomi.domain.entry.service.EntryChapterFilters
import tachiyomi.domain.entry.service.EntryChapterProgress
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.SectionExpansion
import tachiyomi.domain.entry.service.chapterProgress
import tachiyomi.domain.entry.service.chapterSections
import tachiyomi.domain.entry.service.isSourceMergedShow
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID

/** What an entry's chapter list is empty because of, though the entry has chapters. */
enum class ChapterListEmptiedBy {
    /** The app-wide "Downloaded only", which the entry's own filters can't turn off. */
    DownloadedOnly,
    Filters,

    /** Every chapter is by an excluded scanlator or in a hidden language. */
    GroupsOrLanguages,
}

data class EntryChapterPresentation(
    /** Chapters left after excluded scanlators and hidden languages but before the list's filters. */
    val unfilteredChapters: List<EntryChapter>,
    val processedChapters: PersistentList<EntryChapterList.Item>,
    /** Null while the list shows a chapter, or the entry has none. */
    val emptiedBy: ChapterListEmptiedBy?,
    val rows: PersistentList<EntryChapterList>,
    val selectedChapters: PersistentList<EntryChapterList.Item>,
    val aggregateMissingCount: Int,
    /** The chapters the excluded scanlators hide, each once in a versions merge. */
    val hiddenByScanlatorCount: Int,
    val hasUnreadChapters: Boolean,
    val hasReadChapters: Boolean,
    /** What [unfilteredChapters] hold in all and unread. */
    val progress: EntryChapterProgress,
    /** Whether any chapter, filtered out or not, is filler, which offers its filter. */
    val hasFiller: Boolean,
    /** Whether any chapter, filtered out or not, is locked at its source, which offers its filter. */
    val hasLocked: Boolean,
    /** Whether any chapter has a still or summary, which offers the switch that hides them. */
    val hasPreviews: Boolean,
    /** The shape most of the chapters' stills have, which frames every row's still; null when most don't say. */
    val previewSlotAspectRatio: Float?,
    /** The titles of a versions merge; empty for any other entry. */
    val versions: PersistentList<EntryMergeVersion>,
    /** In a versions merge, each listed copy's place among its chapter's copies, by chapter ID. */
    val versionRows: Map<Long, EntryChapterVersionRow>,
    /** The section each chapter is listed in, filtered out or not. */
    val groupByChapterId: Map<Long, ChapterGroupId>,
    private val rawIndexByChapterId: Map<Long, Int>,
    private val processedIndexByChapterId: Map<Long, Int>,
    private val rowIndexByChapterId: Map<Long, Int>,
    private val selectedChapterIds: PersistentSet<Long>,
    val sourceIds: PersistentSet<Long>,
) {
    val isAnySelected: Boolean
        get() = selectedChapterIds.isNotEmpty()

    fun rawIndexOf(chapterId: Long): Int? = rawIndexByChapterId[chapterId]

    fun processedIndexOf(chapterId: Long): Int? = processedIndexByChapterId[chapterId]

    fun rowIndexOf(chapterId: Long): Int? = rowIndexByChapterId[chapterId]

    fun updateItems(items: Collection<EntryChapterList.Item>): EntryChapterPresentation {
        var updatedProcessedChapters = processedChapters
        var updatedRows = rows
        var updatedSelectedChapters = selectedChapters
        var updatedSelectedChapterIds = selectedChapterIds
        val rebuildSelectedChapters = items.size > SELECTION_INCREMENTAL_UPDATE_LIMIT

        items.forEach { item ->
            processedIndexByChapterId[item.id]?.let { index ->
                updatedProcessedChapters = updatedProcessedChapters.replacingAt(index, item)
            }
            rowIndexByChapterId[item.id]?.let { index ->
                updatedRows = updatedRows.replacingAt(index, item)
            }
            if (!rebuildSelectedChapters) {
                val selectedIndex = updatedSelectedChapters.indexOfFirst { it.id == item.id }
                val processedIndex = processedIndexByChapterId[item.id]
                if (item.selected && processedIndex != null) {
                    updatedSelectedChapters = if (selectedIndex >= 0) {
                        updatedSelectedChapters.replacingAt(selectedIndex, item)
                    } else {
                        val insertionIndex = updatedSelectedChapters.indexOfFirst { selectedItem ->
                            processedIndexByChapterId.getValue(selectedItem.id) > processedIndex
                        }.takeIf { it >= 0 } ?: updatedSelectedChapters.size
                        updatedSelectedChapters.addingAt(insertionIndex, item)
                    }
                } else if (selectedIndex >= 0) {
                    updatedSelectedChapters = updatedSelectedChapters.removingAt(selectedIndex)
                }
            }
            updatedSelectedChapterIds = if (item.selected) {
                updatedSelectedChapterIds.adding(item.id)
            } else {
                updatedSelectedChapterIds.removing(item.id)
            }
        }

        if (rebuildSelectedChapters) {
            updatedSelectedChapters = updatedProcessedChapters
                .filter(EntryChapterList.Item::selected)
                .toPersistentList()
        }

        return copy(
            processedChapters = updatedProcessedChapters,
            rows = updatedRows,
            selectedChapters = updatedSelectedChapters,
            selectedChapterIds = updatedSelectedChapterIds,
        )
    }
}

private const val SELECTION_INCREMENTAL_UPDATE_LIMIT = 32

internal fun buildChapterPresentation(
    entry: Entry,
    chapters: List<EntryChapterList.Item>,
    memberIds: List<Long>,
    reading: MergedReading,
    memberTitleById: Map<Long, String>,
    /** Only filled for a merge spanning several sources; a single source would repeat on every member header. */
    memberSourceNameById: Map<Long, String>,
    expandedMemberIds: Set<Long>,
    /** The chapters of a versions merge whose other copies are unfolded. */
    expandedVersionIds: Set<Long>,
    /** The members whose last refresh failed. */
    memberFailures: Map<Long, EntryMergeVersionFailure>,
    chapterGroups: List<EntryChapterGroup>,
    groupExpansion: SectionExpansion<ChapterGroupId>,
    /** The chapter to continue with, whose group opens expanded. */
    continueTargetChapterId: Long?,
    childListFeature: EntryChildListFeature,
    scanlatorFilterFeature: EntryScanlatorFilterFeature,
    scanlatorFilterState: EntryScanlatorFilterStateResult,
    languages: EntryLanguages,
    hideMissingChapters: Boolean,
    downloadedOnly: Boolean,
    /** The time the chapters' locks are read at, so a scheduled chapter whose time has come reads as open. */
    now: Long,
): EntryChapterPresentation {
    val scanlatorFilteredChapters = when (scanlatorFilterState) {
        is EntryScanlatorFilterStateResult.Available -> {
            when (
                val filtered = scanlatorFilterFeature.filter(
                    entry = entry,
                    chapters = chapters.map { it.chapter },
                    excludedScanlators = scanlatorFilterState.state.excludedScanlators,
                )
            ) {
                is EntryScanlatorFilterResult.Available -> {
                    val visibleIds = filtered.chapters.mapTo(hashSetOf(), EntryChapter::id)
                    chapters.filter { it.chapter.id in visibleIds }
                }
                is EntryScanlatorFilterResult.Inapplicable -> chapters
            }
        }
        is EntryScanlatorFilterStateResult.Inapplicable -> chapters
    }
    val unfilteredChapters = scanlatorFilteredChapters.filterNot { languages.hides(it.chapter) }
    val progress = unfilteredChapters.map(EntryChapterList.Item::chapter)
        .chapterProgress(entry, memberIds, reading, now)
    val hiddenByScanlatorCount = if (scanlatorFilteredChapters.size == chapters.size) {
        0
    } else {
        chapters.filterNot { languages.hides(it.chapter) }
            .map(EntryChapterList.Item::chapter)
            .chapterProgress(entry, memberIds, reading, now)
            .totalCount - progress.totalCount
    }
    val hasFiller = chapters.any { it.chapter.kind == ChapterKind.FILLER }
    // An active filter keeps its row, so it can be turned off once the chapters it kept out have opened
    val hasLocked = entry.lockedFilter != TriState.DISABLED || chapters.any { !it.chapter.access.isOpen }
    val hasPreviews = chapters.any { it.chapter.previewUrl != null || it.chapter.summary != null }
    val previewSlotAspectRatio = chapters.map(EntryChapterList.Item::chapter)
        .filter { it.previewUrl != null }
        .groupingBy(EntryChapter::previewAspectRatio)
        .eachCount()
        .maxByOrNull { it.value }
        ?.key
    val groupByChapterId = chapters.map(EntryChapterList.Item::chapter).chapterSections()
    val expandedGroupIds = groupExpansion.shown(groupByChapterId[continueTargetChapterId])
    val filteredChapters = unfilteredChapters.applyFilters(entry, reading, downloadedOnly, now)
    val emptiedBy = when {
        chapters.isEmpty() || filteredChapters.isNotEmpty() -> null
        unfilteredChapters.isEmpty() -> ChapterListEmptiedBy.GroupsOrLanguages
        downloadedOnly && entry.source != LOCAL_SOURCE_ID &&
            unfilteredChapters.none(EntryChapterList.Item::isDownloaded) -> ChapterListEmptiedBy.DownloadedOnly
        else -> ChapterListEmptiedBy.Filters
    }
    val itemByChapterId = filteredChapters.associateBy { it.chapter.id }
    val result = childListFeature.displayList(
        EntryChildListRequest(
            entry = entry,
            chapters = filteredChapters.map(EntryChapterList.Item::chapter),
            reading = reading,
            memberIds = memberIds,
            memberTitleById = memberTitleById,
            includeGaps = !hideMissingChapters,
            chapterGroups = chapterGroups,
            allChapters = chapters.map(EntryChapterList.Item::chapter),
            failedMemberIds = memberFailures.keys,
        ),
    )
    if (result is EntryChildListResult.Inapplicable) {
        return EntryChapterPresentation(
            unfilteredChapters = unfilteredChapters.map(EntryChapterList.Item::chapter),
            processedChapters = persistentListOf(),
            emptiedBy = emptiedBy,
            rows = persistentListOf(),
            selectedChapters = persistentListOf(),
            aggregateMissingCount = 0,
            hiddenByScanlatorCount = hiddenByScanlatorCount,
            hasUnreadChapters = false,
            hasReadChapters = chapters.any { it.chapter.read },
            progress = progress,
            hasFiller = hasFiller,
            hasLocked = hasLocked,
            hasPreviews = hasPreviews,
            previewSlotAspectRatio = previewSlotAspectRatio,
            versions = persistentListOf(),
            versionRows = emptyMap(),
            groupByChapterId = groupByChapterId,
            rawIndexByChapterId = chapters.indexByChapterId(),
            processedIndexByChapterId = emptyMap(),
            rowIndexByChapterId = emptyMap(),
            selectedChapterIds = chapters.selectedChapterIds(),
            sourceIds = chapters.sourceIds(),
        )
    }
    val display = (result as EntryChildListResult.Available).display
    val chaptersByMember = filteredChapters.groupBy { it.chapter.entryId }
    val chaptersByGroup = filteredChapters.groupBy { groupByChapterId[it.id] }
    // Rows after a collapsed member's header belong to that member until the next member header, and rows after a
    // collapsed group's header to that group until the next header of either kind.
    var inCollapsedMember = false
    var inCollapsedGroup = false
    val versionRows = mutableMapOf<Long, EntryChapterVersionRow>()
    val readingMemberId = reading.readingMemberId ?: memberIds.firstOrNull()
    val rawItemByChapterId by lazy { chapters.associateBy { it.chapter.id } }
    val rawChaptersByMember by lazy { chapters.map(EntryChapterList.Item::chapter).groupBy(EntryChapter::entryId) }
    fun versionSourceName(memberId: Long) = memberSourceNameById[memberId] ?: memberTitleById[memberId]
    val versions = if (reading.kind == MergeKind.VERSIONS) {
        memberIds.map { memberId ->
            val memberChapters = rawChaptersByMember[memberId].orEmpty()
            EntryMergeVersion(
                entryId = memberId,
                name = versionSourceName(memberId).orEmpty(),
                latest = memberChapters.filter(
                    EntryChapter::isRecognizedNumber,
                ).maxByOrNull(EntryChapter::chapterNumber),
                lastNewAt = memberChapters.lastNewAt(),
                reading = memberId == readingMemberId,
                failure = memberFailures[memberId],
            )
        }.toPersistentList()
    } else {
        persistentListOf()
    }
    val rows: PersistentList<EntryChapterList> = display.rows.flatMap { row ->
        when (row) {
            is EntryChildListRow.Child -> {
                val item = itemByChapterId[row.chapter.id]?.takeUnless { inCollapsedMember || inCollapsedGroup }
                if (item == null || reading.kind != MergeKind.VERSIONS) return@flatMap listOfNotNull(item)
                val expanded = item.id in expandedVersionIds && row.otherVersions.isNotEmpty()
                versionRows[item.id] = EntryChapterVersionRow(
                    otherCount = row.otherVersions.size,
                    expanded = expanded,
                    sourceName = versionSourceName(item.chapter.entryId).takeIf {
                        item.chapter.entryId != readingMemberId
                    },
                    unfolded = false,
                )
                val unfolded = if (expanded) row.otherVersions.mapNotNull { rawItemByChapterId[it.id] } else emptyList()
                unfolded.forEach { copy ->
                    versionRows[copy.id] = EntryChapterVersionRow(
                        otherCount = 0,
                        expanded = false,
                        sourceName = versionSourceName(copy.chapter.entryId),
                        unfolded = true,
                    )
                }
                listOf(item) + unfolded
            }
            is EntryChildListRow.MemberHeader -> {
                val memberChapters = chaptersByMember[row.entryId].orEmpty()
                val expanded = row.entryId in expandedMemberIds
                inCollapsedMember = !expanded
                inCollapsedGroup = false
                listOf(
                    EntryChapterList.MemberHeader(
                        entryId = row.entryId,
                        title = row.title,
                        sourceName = memberSourceNameById[row.entryId],
                        childCount = memberChapters.size.takeUnless { entry.isSourceMergedShow(row.entryId) },
                        unreadCount = memberChapters.count { !it.chapter.read },
                        expanded = expanded,
                        lastNewAt = rawChaptersByMember[row.entryId].orEmpty().lastNewAt(),
                        failure = memberFailures[row.entryId],
                    ),
                )
            }
            is EntryChildListRow.GroupHeader -> {
                val groupChapters = chaptersByGroup[row.section].orEmpty()
                val expanded = row.section in expandedGroupIds
                inCollapsedGroup = !expanded
                listOfNotNull(
                    EntryChapterList.GroupHeader(
                        group = row.section,
                        title = row.title,
                        childCount = groupChapters.size,
                        unreadCount = groupChapters.count { !it.chapter.read },
                        expanded = expanded,
                        nested = memberIds.size > 1 && reading.kind == MergeKind.PARTS,
                    ).takeUnless { inCollapsedMember },
                )
            }
            is EntryChildListRow.MissingCount -> listOfNotNull(
                EntryChapterList.MissingCount(
                    id = row.id,
                    count = row.count,
                ).takeUnless { inCollapsedMember || inCollapsedGroup },
            )
            is EntryChildListRow.HiddenCount -> listOfNotNull(
                EntryChapterList.HiddenCount(
                    id = row.id,
                    count = row.count,
                ).takeUnless { inCollapsedMember || inCollapsedGroup },
            )
        }
    }.toPersistentList()
    val processedChapters = display.rows.mapNotNull { row ->
        (row as? EntryChildListRow.Child)?.let { itemByChapterId[it.chapter.id] }
    }.toPersistentList()
    return EntryChapterPresentation(
        unfilteredChapters = unfilteredChapters.map(EntryChapterList.Item::chapter),
        processedChapters = processedChapters,
        emptiedBy = emptiedBy,
        rows = rows,
        selectedChapters = processedChapters.filter(EntryChapterList.Item::selected).toPersistentList(),
        aggregateMissingCount = display.aggregateMissingCount,
        hiddenByScanlatorCount = hiddenByScanlatorCount,
        hasUnreadChapters = processedChapters.any { !it.chapter.read },
        hasReadChapters = chapters.any { it.chapter.read },
        progress = progress,
        hasFiller = hasFiller,
        hasLocked = hasLocked,
        hasPreviews = hasPreviews,
        previewSlotAspectRatio = previewSlotAspectRatio,
        versions = versions,
        versionRows = versionRows,
        groupByChapterId = groupByChapterId,
        rawIndexByChapterId = chapters.indexByChapterId(),
        processedIndexByChapterId = processedChapters.indexByChapterId(),
        rowIndexByChapterId = rows.mapIndexedNotNull { index, row ->
            (row as? EntryChapterList.Item)?.let { it.id to index }
        }.toMap(),
        selectedChapterIds = chapters.selectedChapterIds(),
        sourceIds = chapters.sourceIds(),
    )
}

/** When the newest of [this] chapters came out; null when none is dated. */
private fun List<EntryChapter>.lastNewAt(): Long? = maxOfOrNull(EntryChapter::dateUpload)?.takeIf { it > 0 }

private fun List<EntryChapterList.Item>.indexByChapterId(): Map<Long, Int> =
    mapIndexed { index, item -> item.id to index }.toMap()

private fun List<EntryChapterList.Item>.selectedChapterIds(): PersistentSet<Long> =
    asSequence()
        .filter(EntryChapterList.Item::selected)
        .map(EntryChapterList.Item::id)
        .toPersistentSet()

private fun List<EntryChapterList.Item>.sourceIds(): PersistentSet<Long> =
    asSequence()
        .map { it.entry.source }
        .toPersistentSet()

internal fun List<EntryChapterList.Item>.applyFilters(
    entry: Entry,
    reading: MergedReading,
    downloadedOnly: Boolean,
    now: Long,
): List<EntryChapterList.Item> {
    val filters = EntryChapterFilters(entry, downloadedOnly, now)
    if (!filters.active) return this
    val isLocalEntry = entry.source == LOCAL_SOURCE_ID
    val downloadedIds = if (isLocalEntry) {
        null
    } else {
        filter(EntryChapterList.Item::isDownloaded).mapTo(hashSetOf()) {
            it.id
        }
    }
    val shownIds = filters.shownIds(map(EntryChapterList.Item::chapter), reading) { chapter ->
        downloadedIds == null || chapter.id in downloadedIds
    }
    return filter { it.id in shownIds }
}
