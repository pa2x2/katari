package app.katari.entry.interactions.navigation

import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryLanguageRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.service.EntryChildOwnershipResolutionPort
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.mergedByMember

internal interface EntryContinueBatchPreparation {
    suspend fun prepare(entries: List<Entry>): Map<Long, EntryContinuePreparedInput>

    /**
     * Like [prepare], except that an entry read title after title whose list shows every chapter gets only the chapters
     * [EntryChapterRepository.getContinueAvailabilityCandidatesByEntryIds] gives and their progress. Continue finds a
     * chapter in that input exactly when it finds one in [prepare]'s, but not necessarily the same one.
     */
    suspend fun prepareAvailability(entries: List<Entry>): Map<Long, EntryContinuePreparedInput>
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
    private val languageRepository: EntryLanguageRepository,
    private val chapterVisibility: EntryContinueChapterVisibility,
) : EntryContinueBatchPreparation {
    override suspend fun prepare(entries: List<Entry>): Map<Long, EntryContinuePreparedInput> {
        return prepareByProfile(entries, availabilityOnly = false)
    }

    override suspend fun prepareAvailability(entries: List<Entry>): Map<Long, EntryContinuePreparedInput> {
        return prepareByProfile(entries, availabilityOnly = true)
    }

    private suspend fun prepareByProfile(
        entries: List<Entry>,
        availabilityOnly: Boolean,
    ): Map<Long, EntryContinuePreparedInput> {
        return buildMap {
            entries.distinctBy(Entry::id)
                .groupBy(Entry::profileId)
                .forEach { (profileId, profileEntries) ->
                    putAll(prepareProfile(profileId, profileEntries, availabilityOnly))
                }
        }
    }

    private suspend fun prepareProfile(
        profileId: Long,
        entries: List<Entry>,
        availabilityOnly: Boolean,
    ): Map<Long, EntryContinuePreparedInput> {
        val ownershipByEntryId = childOwnership.resolveChildOwnership(
            profileId = profileId,
            entryIds = entries.mapTo(mutableSetOf(), Entry::id),
        )
        val ownersByEntryId = entries.associate { entry ->
            entry.id to ownershipByEntryId[entry.id]?.orderedOwners.orEmpty().ifEmpty { listOf(entry) }
        }
        val mergeKindByEntryId = entries.associate { entry ->
            entry.id to (ownershipByEntryId[entry.id]?.mergeKind ?: MergeKind.PARTS)
        }
        val listOwnerByEntryId = entries.associate { entry ->
            val visibleEntryId = ownershipByEntryId[entry.id]?.visibleEntryId ?: entry.id
            entry.id to if (visibleEntryId == entry.id) {
                entry
            } else {
                ownersByEntryId.getValue(entry.id).find { it.id == visibleEntryId } ?: entry
            }
        }
        fun ownerIdsOf(selected: List<Entry>) = selected.flatMapTo(mutableSetOf()) { entry ->
            ownersByEntryId.getValue(entry.id).map(Entry::id)
        }

        // A versions merge goes on after the last chapter read in any title, and a title in several languages past the
        // chapters read in another one, so both need the read chapters too
        val (versionEntries, partEntries) = entries.partition { mergeKindByEntryId[it.id] == MergeKind.VERSIONS }
        val severalLanguagesIds = languageRepository.getByEntryIds(ownerIdsOf(partEntries))
            .filterValues { languages -> languages.count { !it.hidden } > 1 }
            .keys
        val wholeOwnerIds = ownerIdsOf(versionEntries) + severalLanguagesIds
        val (narrowedEntries, fullEntries) = entries.partition { entry ->
            availabilityOnly &&
                mergeKindByEntryId[entry.id] == MergeKind.PARTS &&
                chapterVisibility.showsEveryChapter(listOwnerByEntryId.getValue(entry.id))
        }
        val candidateOwnerIds = ownerIdsOf(fullEntries) - wholeOwnerIds
        val narrowedOwnerIds = ownerIdsOf(narrowedEntries) - candidateOwnerIds - wholeOwnerIds

        val narrowedChapters = chapterRepository.getContinueAvailabilityCandidatesByEntryIds(narrowedOwnerIds)
        val chaptersByEntryId = (
            chapterRepository.getContinueCandidatesByEntryIds(candidateOwnerIds) +
                chapterRepository.getChaptersByEntryIdsAwait(wholeOwnerIds, leaveOutHidden = true) +
                narrowedChapters
            )
            .groupBy(EntryChapter::entryId)
        // An owner with nothing Continue can land on needs no progress
        val fullProgressOwnerIds = (candidateOwnerIds + wholeOwnerIds).filterTo(mutableSetOf()) {
            it in chaptersByEntryId
        }
        val progressByEntryId = (
            progressRepository.getByEntryIds(fullProgressOwnerIds) +
                progressRepository.getByChapterIds(narrowedChapters.map(EntryChapter::id))
            )
            .groupBy(EntryProgressState::entryId)

        return entries.associate { entry ->
            val owners = ownersByEntryId.getValue(entry.id)
            val chapters = owners
                .map { owner -> chaptersByEntryId[owner.id].orEmpty() }
                .mergedByMember(entry)
            val progressStates = chapters.map(EntryChapter::entryId)
                .distinct()
                .flatMap { ownerId -> progressByEntryId[ownerId].orEmpty() }
            entry.id to chapterVisibility.shown(
                listOwner = listOwnerByEntryId.getValue(entry.id),
                owners = owners,
                input = EntryContinuePreparedInput(chapters, progressStates, mergeKindByEntryId.getValue(entry.id)),
            )
        }
    }
}
