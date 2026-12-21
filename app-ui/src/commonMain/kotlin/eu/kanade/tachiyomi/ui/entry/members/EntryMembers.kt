package eu.kanade.tachiyomi.ui.entry.members

import app.katari.entry.interactions.merge.EntryMergeEditorProjection
import app.katari.entry.interactions.merge.EntryMergeFeature
import app.katari.entry.interactions.merge.EntryMergeMetadataRefreshFeature
import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import app.katari.entry.interactions.merge.EntryMergePreparationResult
import app.katari.entry.interactions.merge.EntryMergePrepareIntent
import app.katari.entry.interactions.merge.EntryMergeSubject
import app.katari.library.search.librarySearchQuery
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.entry.components.mergedSourceNames
import eu.kanade.tachiyomi.source.entry.EntryContentRating
import eu.kanade.tachiyomi.source.getDisplayNameForEntryInfo
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.mergeKind
import tachiyomi.domain.source.model.SourceDisplayInfo
import tachiyomi.domain.source.service.SourceManager

/**
 * The entries an entry screen covers: the entry alone, or every member of the merge it belongs to, unless the screen
 * opened one member on its own with [bypassMerge].
 */
@AssistedInject
class EntryMembers(
    @Assisted private val entryId: Long,
    @Assisted private val bypassMerge: Boolean,
    private val getEntry: GetEntry,
    private val getEntryWithChapters: GetEntryWithChapters,
    private val entryRepository: EntryRepository,
    private val entryChapterRepository: EntryChapterRepository,
    private val entryMergeFeature: EntryMergeFeature,
    private val entryMergeNavigationFeature: EntryMergeNavigationFeature,
    private val entryMergeMetadataRefreshFeature: EntryMergeMetadataRefreshFeature,
    private val sourceManager: SourceManager,
    private val sourcePreferences: SourcePreferences,
) {

    @AssistedFactory
    fun interface Factory {
        fun create(entryId: Long, bypassMerge: Boolean): EntryMembers
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun entryAndChapters(): Flow<Pair<Entry, List<EntryChapter>>> {
        return getEntry.subscribe(entryId).flatMapLatest { entry ->
            getEntryWithChapters.subscribe(entry, bypassMerge = bypassMerge)
        }
    }

    /** The entry with the ids of the members it shows, again whenever the merge changes. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun displayedIdChanges(): Flow<Pair<Entry, List<Long>>> {
        return getEntry.subscribe(entryId).flatMapLatest { entry ->
            entryMergeFeature.observeExisting(entry).map { editor ->
                val memberIds = if (bypassMerge) {
                    listOf(entry.id)
                } else {
                    editor?.entries?.map { it.entry.id }.orEmpty().ifEmpty { listOf(entry.id) }
                }
                entry to memberIds
            }
        }
    }

    /**
     * On a title opened on its own, the merged entry it belongs to, again whenever the merge, the merged entry or its
     * chapters change; null on any other screen and while the title belongs to no merge.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun mergedEntryChanges(): Flow<MergedEntrySummary?> {
        if (!bypassMerge) return flowOf(null)
        return getEntry.subscribe(entryId).flatMapLatest { entry ->
            entryMergeFeature.observeExisting(entry).flatMapLatest { editor ->
                val target = editor?.entries?.firstOrNull { it.reference == editor.target }?.entry
                if (target == null || editor.entries.size < 2) {
                    flowOf(null)
                } else {
                    getEntryWithChapters.subscribe(target, bypassMerge = false).map { (mergedEntry, chapters) ->
                        MergedEntrySummary(
                            entry = mergedEntry,
                            titleCount = editor.entries.size,
                            chapterCount = chapters.size,
                        )
                    }
                }
            }
        }
    }

    suspend fun displayedIds(): List<Long> {
        if (bypassMerge) return listOf(entryId)
        val entry = entry(entryId) ?: return listOf(entryId)
        return existingMergeEditor(entry)?.entries?.map { it.entry.id }.orEmpty().ifEmpty { listOf(entryId) }
    }

    suspend fun displayedChapters(): List<EntryChapter> {
        val entry = entry(entryId) ?: return emptyList()
        return getEntryWithChapters.awaitChapters(entry, bypassMerge = bypassMerge)
    }

    suspend fun forEachDisplayed(block: suspend (Entry) -> Unit) {
        displayedIds().forEach { memberId ->
            entry(memberId)?.let { memberEntry -> block(memberEntry) }
        }
    }

    suspend fun presentation(entry: Entry): EntryMembersPresentation {
        val editor = existingMergeEditor(entry)
        val mergeGroupMemberIds = editor?.entries?.map { it.entry.id }.orEmpty()
            .ifEmpty { listOf(entry.id) }
            .toImmutableList()
        val memberIds = if (bypassMerge) {
            persistentListOf(entry.id)
        } else {
            mergeGroupMemberIds
        }
        val membersById = editor?.entries.orEmpty().associateBy { it.entry.id }
        val members = memberIds.mapNotNull { memberId -> membersById[memberId]?.entry ?: entry(memberId) }
        val shown = members.ifEmpty { listOf(entry) }
        val sources = shown
            .map(Entry::source)
            .distinct()
            .map(sourceManager::getDisplayInfo)
        val sourceNameById = sources.associate { it.id to it.getDisplayNameForEntryInfo(sourcePreferences) }
        val sourceName = mergedSourceNames(sourceNameById.values.toList())
        val mergeTargetId = mergeTargetId(editor, entry)
        return EntryMembersPresentation(
            sourceName = sourceName,
            sourceSearchQuery = sources.singleOrNull()?.librarySearchQuery() ?: sourceName,
            isMultiSource = sources.size > 1,
            isSourceMissing = sources.any(SourceDisplayInfo::isMissing),
            contentRating = shown.mapNotNull(Entry::contentRating).maxOrNull(),
            memberIds = memberIds,
            memberTitleById = members.associate { it.id to it.displayTitle },
            memberSourceNameById = if (sources.size > 1) {
                members.associate { it.id to sourceNameById.getValue(it.source) }
            } else {
                emptyMap()
            },
            mergeTargetId = mergeTargetId,
            mergeGroupMemberIds = mergeGroupMemberIds,
            mergeKind = members.find { it.id == mergeTargetId }?.mergeKind(members) ?: MergeKind.PARTS,
        )
    }

    private suspend fun mergeTargetId(editor: EntryMergeEditorProjection?, entry: Entry): Long =
        editor?.entries?.firstOrNull { it.reference == editor.target }?.entry?.id
            ?: entryMergeNavigationFeature.resolveNavigation(
                EntryMergeSubject(entry.profileId, entry.id),
            ).visibleEntryId

    suspend fun existingMergeEditor(entry: Entry): EntryMergeEditorProjection? {
        return when (val result = entryMergeFeature.prepare(EntryMergePrepareIntent(listOf(entry)))) {
            is EntryMergePreparationResult.Ready -> result.editor
            is EntryMergePreparationResult.Rejected -> null
        }
    }

    /** The members a merged entry still has to fetch from their sources; [current] is the entry as last shown. */
    suspend fun needingRefresh(current: Entry?): List<Entry> {
        val members = refreshOwners(current)
        if (members.size <= 1) return members

        return members.filter { memberEntry ->
            // A merged entry from a source holds no chapters; its members are in the merge already
            !memberEntry.initialized || (
                !memberEntry.mergedBySource &&
                    entryChapterRepository.getChaptersByEntryIdAwait(memberEntry.id, applyScanlatorFilter = false)
                        .isEmpty()
                )
        }
    }

    suspend fun toRefreshFromSource(manualFetch: Boolean, current: Entry?): List<Entry> {
        val mergedMembers = refreshOwners(current)
        if (mergedMembers.size <= 1) {
            return listOfNotNull(current ?: entry(entryId))
        }

        return if (manualFetch) {
            mergedMembers
        } else {
            needingRefresh(current)
        }
    }

    private suspend fun refreshOwners(current: Entry?): List<Entry> {
        val entry = current ?: entry(entryId) ?: return emptyList()
        return if (bypassMerge) {
            listOf(entry)
        } else {
            entryMergeMetadataRefreshFeature.resolveOwners(entry).orderedOwners
        }
    }

    suspend fun entry(id: Long): Entry? {
        return runCatching { entryRepository.getEntryById(id) }.getOrNull()
    }
}

data class EntryMembersPresentation(
    val sourceName: String,
    val sourceSearchQuery: String,
    val isMultiSource: Boolean,
    /** Whether any member's source is missing, not just the visible entry's. */
    val isSourceMissing: Boolean,
    /** The highest rating the shown members' sources gave; null while none gave one. */
    val contentRating: EntryContentRating?,
    val memberIds: ImmutableList<Long>,
    val memberTitleById: Map<Long, String>,
    val memberSourceNameById: Map<Long, String>,
    val mergeTargetId: Long,
    val mergeGroupMemberIds: ImmutableList<Long>,
    /** How the shown members relate; a title opened on its own reads like parts. */
    val mergeKind: MergeKind,
)

/** The merged entry a title opened on its own belongs to; [entry] is its Root, whose name and cover it shows. */
data class MergedEntrySummary(
    val entry: Entry,
    val titleCount: Int,
    val chapterCount: Int,
)
