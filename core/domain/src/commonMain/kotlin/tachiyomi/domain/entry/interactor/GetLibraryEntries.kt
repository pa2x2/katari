package tachiyomi.domain.entry.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import tachiyomi.core.common.util.lang.debounceAfterFirst
import tachiyomi.core.common.util.lang.resubscribeOnFailure
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.repository.CategoryRepository
import tachiyomi.domain.category.repository.LibraryCategoryMappingObserver
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterCounts
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.repository.LibraryLastReadObserver
import tachiyomi.domain.entry.service.EntryChapterProgress
import tachiyomi.domain.entry.service.EntryLibraryGroupResolution
import tachiyomi.domain.entry.service.EntryLibraryGroupingResolutionPort
import tachiyomi.domain.entry.service.EntryLibraryProgressMember
import tachiyomi.domain.entry.service.EntryLibraryProgressResolution
import tachiyomi.domain.entry.service.EntryLibraryProgressResolutionPort
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.chapterProgress
import tachiyomi.domain.entry.service.mergeKind
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.domain.library.model.LibraryItemSource
import tachiyomi.domain.source.service.EntrySourceDescriptionResolutionPort
import tachiyomi.domain.source.service.HiddenSourceIds
import tachiyomi.domain.source.service.SourceManager
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

@Inject
class GetLibraryEntries(
    private val entryRepository: EntryRepository,
    private val entryChapterRepository: EntryChapterRepository,
    private val entryLibraryProgressResolver: EntryLibraryProgressResolutionPort,
    private val categoryRepository: CategoryRepository,
    private val libraryGrouping: EntryLibraryGroupingResolutionPort,
    private val hiddenSourceIds: HiddenSourceIds,
    private val sourceManager: SourceManager,
    private val sourceDescription: EntrySourceDescriptionResolutionPort,
) {

    suspend fun await(): List<LibraryItem> = build(entryRepository.getLibraryEntries()).shown()

    suspend fun await(profileId: Long): List<LibraryItem> =
        build(entryRepository.getFavoritesByProfile(profileId)).shown()

    /** How many library titles turning [sourceId] off hides, which are those no other source that is on has. */
    suspend fun countHiddenBy(sourceId: Long): Int {
        val favorites = entryRepository.getLibraryEntries()
        val profileId = favorites.firstOrNull()?.profileId ?: return 0
        return hiddenTitlesBySource(favorites, hiddenSourceIds.get(profileId) + sourceId)[sourceId] ?: 0
    }

    /** How many library titles each source that is off hides, as [countHiddenBy] counts them. */
    fun subscribeHiddenBySource(): Flow<Map<Long, Int>> = combine(
        entryRepository.getLibraryEntriesAsFlow().distinctUntilChanged(),
        hiddenSourceIds.subscribe(),
    ) { favorites, turnedOff -> hiddenTitlesBySource(favorites, turnedOff) }

    private suspend fun hiddenTitlesBySource(favorites: List<Entry>, turnedOff: Set<Long>): Map<Long, Int> {
        if (favorites.none { it.source in turnedOff }) return emptyMap()
        return libraryGrouping.resolveLibraryGrouping(favorites.first().profileId, favorites).groups
            .map { group -> group.orderedEntries.mapTo(mutableSetOf(), Entry::source) }
            .filter(turnedOff::containsAll)
            .flatten()
            .groupingBy { it }
            .eachCount()
    }

    private suspend fun build(favorites: List<Entry>): List<LibraryItem> {
        if (favorites.isEmpty()) return emptyList()
        val profileId = favorites.first().profileId
        return buildItems(
            profileId = profileId,
            favorites = favorites,
            groups = libraryGrouping.resolveLibraryGrouping(profileId, favorites).groups.map { it.toIdentity() },
            hiddenSources = hiddenSourceIds.get(profileId),
        )
    }

    fun subscribe(): Flow<List<LibraryItem>> {
        return observeEntries(entryRepository.getLibraryEntriesAsFlow()).map { it.shown() }
    }

    fun subscribe(profileId: Long): Flow<List<LibraryItem>> = subscribeWithHidden(profileId).map { it.shown() }

    /** The whole library, with the titles it leaves out marked [LibraryItem.isHidden]. */
    fun subscribeWithHidden(profileId: Long): Flow<List<LibraryItem>> {
        return observeEntries(
            entries = entryRepository.getLibraryEntriesAsFlow(profileId),
            expectedProfileId = profileId,
        )
    }

    /** The library titles made of [entryIds], such as the one a merged title's entries are shown as. */
    fun subscribe(entryIds: Collection<Long>): Flow<List<LibraryItem>> {
        return observeEntries(
            entryRepository.getEntriesByIdsAsFlow(entryIds.toList())
                .map { entries -> entries.filter(Entry::favorite) }
                .distinctUntilChanged(),
        ).map { it.shown() }
    }

    private fun observeEntries(
        entries: Flow<List<Entry>>,
        expectedProfileId: Long? = null,
    ): Flow<List<LibraryItem>> {
        return observeLibraryFavoriteSets(entries, expectedProfileId)
            .debounceAfterFirst(LIBRARY_INVALIDATION_DEBOUNCE)
            .flatMapLatest { observation ->
                when (observation) {
                    LibraryFavoriteSetObservation.Empty -> flowOf(emptyList())
                    is LibraryFavoriteSetObservation.Populated -> observeMembership(observation)
                }
            }
            .resubscribeOnFailure(this@GetLibraryEntries)
    }

    private fun observeMembership(
        observation: LibraryFavoriteSetObservation.Populated,
    ): Flow<List<LibraryItem>> = flow {
        val initialFavorites = observation.updates.receive()
        val favorites = flow {
            emit(initialFavorites)
            emitAll(observation.updates.receiveAsFlow())
        }
        val profileId = observation.key.profileId
        val entryIds = observation.key.orderedEntryIds
        val details = combine(
            entryChapterRepository.getChapterCountsByEntryIds(entryIds),
            observeCategoryIds(profileId, entryIds),
            observeLibraryLastRead(profileId),
        ) { chapterCounts, categories, lastRead ->
            LibraryDetailInput(
                chapterCountsByEntryId = chapterCounts,
                categoryIdsByEntryId = categories,
                lastReadByEntryId = lastRead,
            )
        }.distinctUntilChanged()
        var previousInput: LibraryBuildInput? = null
        var previousItems: List<LibraryItem>? = null
        emitAll(
            combine(
                favorites,
                libraryGrouping.observeLibraryGrouping(profileId, flowOf(initialFavorites))
                    .map { grouping -> grouping.groups.map { it.toIdentity() } }
                    .distinctUntilChanged(),
                hiddenSourceIds.subscribe(profileId),
                details,
            ) { currentFavorites, groups, hiddenSources, detailInput ->
                LibraryBuildInput(
                    favorites = currentFavorites,
                    groups = groups,
                    hiddenSources = hiddenSources,
                    chapterCountsByEntryId = detailInput.chapterCountsByEntryId,
                    categoryIdsByEntryId = detailInput.categoryIdsByEntryId,
                    lastReadByEntryId = detailInput.lastReadByEntryId,
                )
            }
                // Any write to the entries table re-emits unchanged favorites, such as when browsing
                // persists catalogue results; rebuilding the whole library for those is wasted work.
                .distinctUntilChanged()
                .debounceAfterFirst(LIBRARY_INVALIDATION_DEBOUNCE)
                .mapLatest { input ->
                    val items = previousInput
                        ?.takeIf(input::isPinOnlyUpdateFrom)
                        ?.let { previousItems?.applyEntryUpdates(input.favorites) }
                        ?: buildItems(
                            favorites = input.favorites,
                            groups = input.groups,
                            hiddenSources = input.hiddenSources,
                            chapterCountsByEntryId = input.chapterCountsByEntryId,
                            categoryIdsByEntryId = input.categoryIdsByEntryId,
                            lastReadByEntryId = input.lastReadByEntryId,
                        )
                    previousInput = input
                    previousItems = items
                    items
                },
        )
    }

    private suspend fun buildItems(
        profileId: Long,
        favorites: List<Entry>,
        groups: List<LibraryGroupIdentity>,
        hiddenSources: Set<Long>,
    ): List<LibraryItem> {
        if (favorites.isEmpty()) return emptyList()

        val entryIds = favorites.map { it.id }
        val chapterCountsByEntryId = entryChapterRepository.getChapterCountsByEntryIds(entryIds).first()
        val categoryIdsByEntryId = categoryRepository.getCategoryIdsByEntryIds(profileId, entryIds)
        val lastReadByEntryId = entryRepository.getLibraryLastRead(profileId)

        return buildItems(
            favorites = favorites,
            groups = groups,
            hiddenSources = hiddenSources,
            chapterCountsByEntryId = chapterCountsByEntryId,
            categoryIdsByEntryId = categoryIdsByEntryId,
            lastReadByEntryId = lastReadByEntryId,
        )
    }

    private fun observeCategoryIds(
        profileId: Long,
        entryIds: List<Long>,
    ): Flow<Map<Long, List<Long>>> {
        return (categoryRepository as? LibraryCategoryMappingObserver)
            ?.observeCategoryIdsByEntryIds(profileId, entryIds)
            ?: flow { emit(categoryRepository.getCategoryIdsByEntryIds(profileId, entryIds)) }
    }

    private fun observeLibraryLastRead(profileId: Long): Flow<Map<Long, Long>> {
        return (entryRepository as? LibraryLastReadObserver)
            ?.observeLibraryLastRead(profileId)
            ?: flow { emit(entryRepository.getLibraryLastRead(profileId)) }
    }

    private suspend fun buildItems(
        favorites: List<Entry>,
        groups: List<LibraryGroupIdentity>,
        hiddenSources: Set<Long>,
        chapterCountsByEntryId: Map<Long, EntryChapterCounts>,
        categoryIdsByEntryId: Map<Long, List<Long>>,
        lastReadByEntryId: Map<Long, Long>,
    ): List<LibraryItem> {
        if (favorites.isEmpty()) return emptyList()

        fun chapterCountsOf(entry: Entry) = chapterCountsByEntryId[entry.id] ?: EntryChapterCounts.NONE

        val progressMembers = favorites.map { entry ->
            EntryLibraryProgressMember(
                entry = entry,
                chapterCounts = chapterCountsOf(entry),
                lastRead = lastReadByEntryId[entry.id] ?: 0L,
            )
        }
        val libraryStateByEntryId = entryLibraryProgressResolver.calculateBatch(progressMembers)
        val itemsById = favorites.associate { entry ->
            entry.id to buildLibraryItem(
                entry = entry,
                memberEntries = listOf(entry),
                chapterCounts = chapterCountsOf(entry),
                categories = categoryIdsByEntryId[entry.id].orDefaultCategory(),
                isMerged = false,
                isHidden = entry.source in hiddenSources,
                libraryState = libraryStateByEntryId.getValue(entry.id),
            )
        }

        val membersByGroup = groups.associateWith { group -> group.orderedEntryIds.mapNotNull(itemsById::get) }
        val versionsProgress = versionsProgress(membersByGroup)
        return membersByGroup.mapNotNull { (group, members) ->
            when {
                members.size > 1 -> mergeEntryItem(group, members, hiddenSources, versionsProgress[group])
                members.size == 1 -> members.single()
                else -> null
            }
        }
    }

    /** The progress of the groups that merge versions, whose copies of a chapter the members' own counts would add up. */
    private suspend fun versionsProgress(
        membersByGroup: Map<LibraryGroupIdentity, List<LibraryItem>>,
    ): Map<LibraryGroupIdentity, EntryChapterProgress> {
        val versions = membersByGroup.filter { (group, members) ->
            group.target(members)?.entry?.mergeKind(members.map(LibraryItem::entry)) == MergeKind.VERSIONS
        }
        if (versions.isEmpty()) return emptyMap()
        val chaptersByEntryId = entryChapterRepository
            .getChaptersByEntryIdsAwait(versions.values.flatten().map { it.entry.id }, leaveOutHidden = true)
            .groupBy(EntryChapter::entryId)
        val now = Clock.System.now().toEpochMilliseconds()
        return versions.mapValues { (group, members) ->
            val memberIds = members.map { it.entry.id }
            memberIds.flatMap { chaptersByEntryId[it].orEmpty() }.chapterProgress(
                entry = checkNotNull(group.target(members)).entry,
                memberIds = memberIds,
                reading = MergedReading(MergeKind.VERSIONS, readingMemberId = null),
                now = now,
            )
        }
    }

    private fun LibraryGroupIdentity.target(members: List<LibraryItem>): LibraryItem? =
        members.firstOrNull { it.entry.id == visibleEntryId } ?: members.firstOrNull()

    /** A merged item lists only its members' visible sources, and is hidden when none of them is. */
    private fun mergeEntryItem(
        group: LibraryGroupIdentity,
        members: List<LibraryItem>,
        hiddenSources: Set<Long>,
        versionsProgress: EntryChapterProgress?,
    ): LibraryItem {
        val target = checkNotNull(group.target(members))
        val isHidden = members.all(LibraryItem::isHidden)
        val sources = members.flatMap(LibraryItem::sources)
            .distinctBy(LibraryItemSource::id)
            .filter { isHidden || it.id !in hiddenSources }
        val singleSourceMember = sources.singleOrNull()?.let { source -> members.first { it.sourceId == source.id } }
        val sourceItemOrientation = singleSourceMember?.sourceItemOrientation ?: EntryItemOrientation.VERTICAL

        val memberSummaries = members.mapNotNull { it.availableProgressSummary }
        val libraryState = if (memberSummaries.size == members.size) {
            entryLibraryProgressResolver.merge(target.entry.type, memberSummaries, versionsProgress)
        } else {
            EntryLibraryProgressResolution.Inapplicable(target.entry.type)
        }

        return target.copy(
            categories = members.flatMap { it.categories }.distinct(),
            sources = sources,
            sourceItemOrientation = sourceItemOrientation,
            isMerged = true,
            memberEntryIds = members.flatMap { it.memberEntryIds },
            memberEntries = members.flatMap { it.memberEntries },
            progressSummary = libraryState,
            latestUpload = members.maxOfOrNull { it.latestUpload } ?: 0L,
            isHidden = isHidden,
        )
    }

    private fun buildLibraryItem(
        entry: Entry,
        memberEntries: List<Entry>,
        chapterCounts: EntryChapterCounts,
        categories: List<Long>,
        isMerged: Boolean,
        isHidden: Boolean,
        libraryState: EntryLibraryProgressResolution,
    ): LibraryItem {
        val source = sourceManager.getOrStub(entry.source)
        val sourceDisplayInfo = sourceManager.getDisplayInfo(entry.source)
        val sourceItemOrientation = sourceDescription.describe(source).itemOrientation

        return LibraryItem(
            entry = entry,
            categories = categories,
            sources = listOf(LibraryItemSource(entry.source, sourceDisplayInfo.name, sourceDisplayInfo.lang)),
            sourceItemOrientation = sourceItemOrientation,
            isLocal = false,
            isMerged = isMerged,
            memberEntryIds = memberEntries.map { LibraryItemKey(entry.type, it.id) },
            memberEntries = memberEntries,
            progressSummary = libraryState,
            latestUpload = chapterCounts.latestUpload.takeIf { it > 0 } ?: entry.lastUpdate,
            downloadCount = 0,
            isHidden = isHidden,
        )
    }

    private fun List<Long>?.orDefaultCategory(): List<Long> {
        return this?.ifEmpty { listOf(Category.UNCATEGORIZED_ID) }
            ?: listOf(Category.UNCATEGORIZED_ID)
    }

    companion object {
        private val LIBRARY_INVALIDATION_DEBOUNCE = 50.milliseconds
    }
}

private fun List<LibraryItem>.shown(): List<LibraryItem> = filterNot(LibraryItem::isHidden)

private data class LibraryBuildInput(
    val favorites: List<Entry>,
    val groups: List<LibraryGroupIdentity>,
    val hiddenSources: Set<Long>,
    val chapterCountsByEntryId: Map<Long, EntryChapterCounts>,
    val categoryIdsByEntryId: Map<Long, List<Long>>,
    val lastReadByEntryId: Map<Long, Long>,
)

private data class LibraryDetailInput(
    val chapterCountsByEntryId: Map<Long, EntryChapterCounts>,
    val categoryIdsByEntryId: Map<Long, List<Long>>,
    val lastReadByEntryId: Map<Long, Long>,
)

private data class LibraryGroupIdentity(
    val visibleEntryId: Long,
    val orderedEntryIds: List<Long>,
)

private fun LibraryBuildInput.isPinOnlyUpdateFrom(previous: LibraryBuildInput): Boolean {
    return groups === previous.groups &&
        hiddenSources === previous.hiddenSources &&
        chapterCountsByEntryId === previous.chapterCountsByEntryId &&
        categoryIdsByEntryId === previous.categoryIdsByEntryId &&
        lastReadByEntryId === previous.lastReadByEntryId &&
        favorites.isPinOnlyUpdateFrom(previous.favorites)
}

private fun List<Entry>.isPinOnlyUpdateFrom(previous: List<Entry>): Boolean {
    if (size != previous.size) return false
    var pinChanged = false
    for (index in indices) {
        val currentEntry = this[index]
        val previousEntry = previous[index]
        pinChanged = pinChanged || currentEntry.libraryPinned != previousEntry.libraryPinned
        if (currentEntry.copy(libraryPinned = false) != previousEntry.copy(libraryPinned = false)) return false
    }
    return pinChanged
}

private fun List<LibraryItem>.applyEntryUpdates(favorites: List<Entry>): List<LibraryItem> {
    val favoritesById = favorites.associateBy(Entry::id)
    return map { item ->
        item.copy(
            entry = favoritesById.getValue(item.entry.id),
            memberEntries = item.memberEntries.map { member -> favoritesById.getValue(member.id) },
        )
    }
}

private fun EntryLibraryGroupResolution.toIdentity() = LibraryGroupIdentity(
    visibleEntryId = visibleEntry.id,
    orderedEntryIds = orderedEntries.map(Entry::id),
)
