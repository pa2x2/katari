package tachiyomi.domain.entry.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.service.EntryChildOwnershipResolutionPort
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.mergedByMember
import tachiyomi.domain.entry.service.sortedForReading
import tachiyomi.domain.entry.service.withoutDuplicateNumbers

/** An entry's chapters, every title's in merge order when it is a merge, and how those titles relate. */
data class MergedChapters(
    val chapters: List<EntryChapter>,
    val memberIds: List<Long>,
    val kind: MergeKind,
    /** The titles' progress, loaded for a versions merge only, where it tells which title is being read. */
    val progress: List<EntryProgressState> = emptyList(),
) {
    /** How a viewer showing [open] of [entry] reads on. */
    fun viewing(entry: Entry, open: EntryChapter): MergedReading =
        MergedReading.viewing(kind, entry, chapters, progress, open)
}

@Inject
class GetEntryWithChapters(
    private val entryChapterRepository: EntryChapterRepository,
    private val childOwnership: EntryChildOwnershipResolutionPort,
    private val progressRepository: EntryProgressRepository,
) {

    fun subscribe(
        entry: Entry,
        bypassMerge: Boolean = false,
    ): Flow<Pair<Entry, List<EntryChapter>>> {
        val owners = if (bypassMerge) {
            flowOf(listOf(entry))
        } else {
            childOwnership.observeChildOwnership(entry.profileId, entry.id)
                .map { resolution -> resolution.orderedOwners.ifEmpty { listOf(entry) } }
        }
        return owners.flatMapLatest { orderedOwners ->
            combine(
                orderedOwners.map { owner ->
                    entryChapterRepository.getChaptersByEntryId(owner.id)
                },
            ) { childLists ->
                entry to childLists.asIterable().mergedByMember(entry)
            }
        }
    }

    suspend fun awaitChapters(
        entry: Entry,
        bypassMerge: Boolean = false,
        leaveOutHidden: Boolean = false,
    ): List<EntryChapter> = awaitMerged(entry, bypassMerge, leaveOutHidden).chapters

    /**
     * [entry]'s chapters, every title's when it is a merge, with how its titles relate. [keptChapterId] stays when
     * [leaveOutHidden] would leave it out, so a chapter opened directly, such as from a notification, still opens.
     */
    suspend fun awaitMerged(
        entry: Entry,
        bypassMerge: Boolean = false,
        leaveOutHidden: Boolean = false,
        keptChapterId: Long? = null,
    ): MergedChapters {
        val ownership = childOwnership.takeUnless { bypassMerge }?.resolveChildOwnership(entry.profileId, entry.id)
        val orderedOwners = ownership?.orderedOwners.orEmpty().ifEmpty { listOf(entry) }
        val chapters = orderedOwners
            .map { owner ->
                val chapters = entryChapterRepository.getChaptersByEntryIdAwait(owner.id, leaveOutHidden)
                if (keptChapterId == null || chapters.any { it.id == keptChapterId }) {
                    chapters
                } else {
                    chapters + listOfNotNull(
                        entryChapterRepository.getChapterById(keptChapterId)?.takeIf { it.entryId == owner.id },
                    )
                }
            }
            .mergedByMember(entry)
        val memberIds = orderedOwners.map(Entry::id)
        val kind = ownership?.mergeKind ?: MergeKind.PARTS
        return MergedChapters(
            chapters = chapters,
            memberIds = memberIds,
            kind = kind,
            progress = if (kind ==
                MergeKind.VERSIONS
            ) {
                progressRepository.getByEntryIds(memberIds.toSet())
            } else {
                emptyList()
            },
        )
    }

    /**
     * [visibleEntry]'s chapters its list doesn't hide, in the order they are read on from [current], open in a viewer;
     * with [deduplicateByNumber], one copy of each number per title ([withoutDuplicateNumbers]).
     */
    suspend fun awaitReadingOnFrom(
        visibleEntry: Entry,
        current: EntryChapter,
        deduplicateByNumber: Boolean,
    ): List<EntryChapter> {
        val merged = awaitMerged(visibleEntry, leaveOutHidden = true, keptChapterId = current.id)
        val ordered = merged.chapters.sortedForReading(visibleEntry, merged.viewing(visibleEntry, current))
        return if (deduplicateByNumber) ordered.withoutDuplicateNumbers(current) else ordered
    }
}
