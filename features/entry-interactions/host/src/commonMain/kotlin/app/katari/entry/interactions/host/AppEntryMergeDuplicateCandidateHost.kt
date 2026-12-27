package app.katari.entry.interactions.host

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.entry.interactions.merge.host.EntryMergeMembershipSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.entry.EntryMapper
import tachiyomi.domain.entry.model.DuplicateEntryCandidate
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.service.duplicate.DuplicateConfig
import tachiyomi.domain.entry.service.duplicate.DuplicateFinder
import tachiyomi.domain.entry.service.duplicate.LibraryTitle
import tachiyomi.domain.entry.service.duplicate.toDuplicateConfig
import tachiyomi.domain.library.service.DuplicatePreferences
import tachiyomi.domain.source.service.SourceManager

internal class AppEntryMergeDuplicateCandidateHost(
    private val handler: DatabaseHandler,
    private val preferences: DuplicatePreferences,
    private val sourceManager: SourceManager,
) {
    suspend fun candidates(
        profileId: Long,
        entry: Entry,
        memberships: List<EntryMergeMembershipSnapshot>,
    ): List<DuplicateEntryCandidate> {
        return detect(
            entry = entry,
            libraryEntries = libraryEntries(profileId),
            memberships = memberships,
            config = preferences.toDuplicateConfig(),
        )
    }

    fun observeCandidates(
        profileId: Long,
        entry: Flow<Entry>,
        memberships: Flow<List<EntryMergeMembershipSnapshot>>,
    ): Flow<List<DuplicateEntryCandidate>> {
        val entriesWithCounts = observeEntriesWithCounts(profileId, entry)
        return combine(
            entriesWithCounts,
            memberships,
            duplicateConfig(),
        ) { entries, currentMemberships, config ->
            detect(
                entry = entries.current,
                sameTypeLibraryEntries = entries.library,
                memberships = currentMemberships,
                config = config,
                counts = entries.counts,
            )
        }
    }

    private fun observeEntriesWithCounts(
        profileId: Long,
        entry: Flow<Entry>,
    ): Flow<DuplicateCandidateEntries> {
        val libraryEntries = handler.subscribeToList {
            entriesQueries.getFavorites(profileId, EntryMapper::mapEntry)
        }
        return observeDuplicateCandidateEntries(entry, libraryEntries) { entryIds ->
            val invalidations = handler.subscribeToList {
                chaptersQueries.getCountsByEntryIds(listOf(entryIds.first())) { entryId, count -> entryId to count }
            }.map { Unit }
            observeDuplicateCandidateCounts(invalidations) { loadCounts(entryIds) }
        }
    }

    private fun duplicateConfig(): Flow<DuplicateConfig> {
        return combine(
            preferences.extendedDuplicateDetectionEnabled.changes(),
            preferences.titleExclusionPatterns.changes(),
        ) { _, _ -> preferences.toDuplicateConfig() }
    }

    private suspend fun libraryEntries(profileId: Long): List<Entry> {
        return handler.awaitList { entriesQueries.getFavorites(profileId, EntryMapper::mapEntry) }
    }

    private suspend fun detect(
        entry: Entry,
        libraryEntries: List<Entry>,
        memberships: List<EntryMergeMembershipSnapshot>,
        config: DuplicateConfig,
    ): List<DuplicateEntryCandidate> {
        require(libraryEntries.all { it.profileId == entry.profileId }) {
            "Merge candidate data cannot cross profiles"
        }
        val sameTypeLibraryEntries = libraryEntries.filter { it.type == entry.type }
        val entryIds = (sameTypeLibraryEntries.map(Entry::id) + entry.id).distinct()
        val counts = if (entryIds.isEmpty()) {
            emptyMap()
        } else {
            loadCounts(entryIds)
        }
        return detect(entry, sameTypeLibraryEntries, memberships, config, counts)
    }

    private suspend fun loadCounts(entryIds: List<Long>): Map<Long, Long> {
        return handler.await(inTransaction = true) {
            loadDuplicateCandidateCounts(entryIds) { entryIdChunk ->
                chaptersQueries.getCountsByEntryIds(entryIdChunk) { entryId, count -> entryId to count }
                    .awaitAsList()
                    .toMap()
            }
        }
    }

    private suspend fun detect(
        entry: Entry,
        sameTypeLibraryEntries: List<Entry>,
        memberships: List<EntryMergeMembershipSnapshot>,
        config: DuplicateConfig,
        counts: Map<Long, Long>,
    ): List<DuplicateEntryCandidate> = withContext(Dispatchers.Default) {
        val membershipByEntry = memberships
            .flatMap { membership -> membership.orderedEntryIds.map { it to membership } }
            .toMap()
        val excludedIds = membershipByEntry[entry.id]?.orderedEntryIds?.toSet() ?: setOf(entry.id)
        DuplicateFinder(config, sourceName = { sourceManager.getDisplayInfo(it).ownName }).find(
            entry = entry,
            library = libraryTitles(sameTypeLibraryEntries, membershipByEntry, counts)
                .filterNot { title -> title.members.any { it.id in excludedIds } },
        )
    }

    private fun libraryTitles(
        libraryEntries: List<Entry>,
        membershipByEntry: Map<Long, EntryMergeMembershipSnapshot>,
        counts: Map<Long, Long>,
    ): List<LibraryTitle> {
        val entriesById = libraryEntries.associateBy(Entry::id)
        val consumed = mutableSetOf<Long>()
        return libraryEntries.mapNotNull { entry ->
            if (!consumed.add(entry.id)) return@mapNotNull null
            val membership = membershipByEntry[entry.id]
            val members = membership?.orderedEntryIds.orEmpty().mapNotNull(entriesById::get).ifEmpty { listOf(entry) }
            consumed += members.map(Entry::id)
            LibraryTitle(
                entry = membership?.targetEntryId?.let(entriesById::get) ?: members.first(),
                members = members,
                count = members.sumOf { counts[it.id] ?: 0L },
            )
        }
    }
}
