package app.katari.entry.interactions.navigation

import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.service.EntryChildOwnershipResolutionPort
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.mergedByMember

internal interface EntryContinueBatchPreparation {
    suspend fun prepare(entries: List<Entry>): Map<Long, EntryContinuePreparedInput>

    suspend fun prepare(
        entries: List<Entry>,
        seed: EntryContinueBatchSeed,
    ): Map<Long, EntryContinuePreparedInput> = prepare(entries)
}

internal data class EntryContinuePreparedInput(
    val chapters: List<EntryChapter>,
    val progressStates: List<EntryProgressState>,
    val mergeKind: MergeKind,
)

internal class DefaultEntryContinueBatchPreparation(
    private val childOwnership: EntryChildOwnershipResolutionPort,
    private val chapterRepository: EntryChapterRepository,
    private val progressRepository: EntryProgressRepository,
    private val chapterVisibility: EntryContinueChapterVisibility,
) : EntryContinueBatchPreparation {
    override suspend fun prepare(entries: List<Entry>): Map<Long, EntryContinuePreparedInput> {
        return prepareWithSeed(entries, seed = null)
    }

    override suspend fun prepare(
        entries: List<Entry>,
        seed: EntryContinueBatchSeed,
    ): Map<Long, EntryContinuePreparedInput> {
        return prepareWithSeed(entries, seed)
    }

    private suspend fun prepareWithSeed(
        entries: List<Entry>,
        seed: EntryContinueBatchSeed?,
    ): Map<Long, EntryContinuePreparedInput> {
        return buildMap {
            entries.distinctBy(Entry::id)
                .groupBy(Entry::profileId)
                .forEach { (profileId, profileEntries) ->
                    putAll(prepareProfile(profileId, profileEntries, seed))
                }
        }
    }

    private suspend fun prepareProfile(
        profileId: Long,
        entries: List<Entry>,
        seed: EntryContinueBatchSeed?,
    ): Map<Long, EntryContinuePreparedInput> {
        val ownershipByEntryId = childOwnership.resolveChildOwnership(
            profileId = profileId,
            entryIds = entries.mapTo(mutableSetOf(), Entry::id),
        )
        val ownersByEntryId = entries.associate { entry ->
            entry.id to ownershipByEntryId[entry.id]?.orderedOwners.orEmpty().ifEmpty { listOf(entry) }
        }
        val ownerIds = ownersByEntryId.values.flatten().map(Entry::id).distinct()
        val mergeKindByEntryId = entries.associate { entry ->
            entry.id to (ownershipByEntryId[entry.id]?.mergeKind ?: MergeKind.PARTS)
        }
        // A versions merge goes on after the last chapter read in any title, so it needs the read chapters too
        val versionOwnerIds = entries.filter { mergeKindByEntryId[it.id] == MergeKind.VERSIONS }
            .flatMap { ownersByEntryId.getValue(it.id) }
            .mapTo(mutableSetOf(), Entry::id)
        val chaptersByEntryId = (
            chapterRepository.getContinueCandidatesByEntryIds(ownerIds - versionOwnerIds) +
                chapterRepository.getChaptersByEntryIdsAwait(versionOwnerIds)
            )
            .groupBy(EntryChapter::entryId)
        val completeOwnerIds = seed?.completeOwnerIds.orEmpty()
        // An owner with nothing Continue can land on needs no progress
        val loadedProgressEntryIds = ownerIds.filterTo(mutableSetOf()) {
            it !in completeOwnerIds && it in chaptersByEntryId
        }
        val progressByEntryId = seed.orEmptyProgressFor(ownerIds)
            .plus(progressRepository.getByEntryIds(loadedProgressEntryIds))
            .groupBy(EntryProgressState::entryId)

        return entries.associate { entry ->
            val owners = ownersByEntryId.getValue(entry.id)
            val chapters = owners
                .map { owner -> chaptersByEntryId[owner.id].orEmpty() }
                .mergedByMember(entry)
            val progressStates = chapters.map(EntryChapter::entryId)
                .distinct()
                .flatMap { ownerId -> progressByEntryId[ownerId].orEmpty() }
            val visibleEntryId = ownershipByEntryId[entry.id]?.visibleEntryId ?: entry.id
            val listOwner = if (visibleEntryId == entry.id) entry else owners.find { it.id == visibleEntryId } ?: entry
            entry.id to chapterVisibility.shown(
                listOwner = listOwner,
                owners = owners,
                input = EntryContinuePreparedInput(chapters, progressStates, mergeKindByEntryId.getValue(entry.id)),
            )
        }
    }
}

private fun EntryContinueBatchSeed?.orEmptyProgressFor(ownerIds: List<Long>): List<EntryProgressState> {
    if (this == null) return emptyList()
    val ownerIdSet = ownerIds.toSet()
    return progressStates.filter { it.entryId in ownerIdSet }
}
