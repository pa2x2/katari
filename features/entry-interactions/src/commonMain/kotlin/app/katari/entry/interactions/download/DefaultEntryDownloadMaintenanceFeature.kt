package app.katari.entry.interactions.download

import app.katari.entry.interactions.download.maintenance.SharedEntryDownloads
import app.katari.entry.interactions.merge.EntryMergeDownloadOwnershipProjection
import app.katari.entry.interactions.merge.EntryMergeSubject
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.first
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID

internal class DefaultEntryDownloadMaintenanceFeature(
    private val types: Set<EntryType>,
    private val interaction: EntryDownloadInteraction,
    private val runtime: EntryDownloadRuntimeFeature,
    private val ownership: EntryMergeDownloadOwnershipProjection,
    private val shared: SharedEntryDownloads,
) : EntryDownloadMaintenanceFeature {
    override fun invalidateCaches(): EntryDownloadMaintenanceResult {
        if (types.isEmpty()) return EntryDownloadMaintenanceResult.NoParticipants
        interaction.invalidateCaches()
        return EntryDownloadMaintenanceResult.Performed
    }

    override fun renameSource(
        oldSource: UnifiedSource,
        newSource: UnifiedSource,
    ): EntryDownloadMaintenanceResult {
        if (types.isEmpty()) return EntryDownloadMaintenanceResult.NoParticipants
        interaction.renameSource(oldSource, newSource)
        return EntryDownloadMaintenanceResult.Performed
    }

    override suspend fun renameEntry(entry: Entry, newTitle: String): EntryDownloadMaintenanceResult {
        if (entry.type !in types) return inapplicable(entry.type)
        interaction.renameEntry(entry, newTitle)
        return EntryDownloadMaintenanceResult.Performed
    }

    override suspend fun inspectEntry(entry: Entry): EntryDownloadMaintenanceInspection {
        if (entry.type !in types) {
            return EntryDownloadMaintenanceInspection.Inapplicable(entry.type)
        }
        val owners = ownership.resolveDownloadOwners(entry.mergeSubject()).orderedOwners
        return if (owners.any { interaction.hasDownloads(it) && !shared.stay(it) }) {
            EntryDownloadMaintenanceInspection.HasDownloads
        } else {
            EntryDownloadMaintenanceInspection.NoDownloads
        }
    }

    override suspend fun downloadsLeavingWith(entries: List<Entry>): Int {
        val counts = runtime.downloadCounts(entries.filter { it.source != LOCAL_SOURCE_ID })
        val leaving = entries.mapTo(HashSet(), Entry::id)
        return entries.sumOf { entry ->
            val count = counts[entry.id] ?: 0
            if (count > 0 && shared.willStay(entry, leaving)) 0 else count
        }
    }

    override suspend fun removeEntryDownloads(entry: Entry): EntryDownloadMaintenanceResult {
        if (entry.type !in types) return inapplicable(entry.type)
        val owners = ownership.resolveDownloadOwners(entry.mergeSubject()).orderedOwners
        return applyRemoval(EntryDownloadRemovalPlan(owners))
    }

    override suspend fun prepareRemoval(entry: Entry): EntryDownloadRemovalPreparation {
        if (entry.type !in types) return EntryDownloadRemovalPreparation.Inapplicable(entry.type)
        val owners = ownership.resolveDownloadOwners(entry.mergeSubject()).orderedOwners
            .filter(interaction::hasDownloads)
        return if (owners.isEmpty()) {
            EntryDownloadRemovalPreparation.NothingToRemove
        } else {
            EntryDownloadRemovalPreparation.Prepared(EntryDownloadRemovalPlan(owners))
        }
    }

    override suspend fun moveDownloads(
        from: Entry,
        to: Entry,
        chapters: List<Pair<EntryChapter, EntryChapter>>,
    ): EntryDownloadMaintenanceResult {
        if (from.type !in types) return inapplicable(from.type)
        interaction.moveDownloads(from, to, chapters.map { (former, current) -> EntryChapterMove(former, current) })
        return EntryDownloadMaintenanceResult.Performed
    }

    override suspend fun applyRemoval(plan: EntryDownloadRemovalPlan): EntryDownloadMaintenanceResult {
        cancelQueuedDownloads(plan.owners)
        val remaining = plan.owners.filter { owner ->
            !shared.stay(owner) && (!interaction.deleteEntryDownloads(owner) || interaction.hasDownloads(owner))
        }
        return if (remaining.isEmpty()) {
            EntryDownloadMaintenanceResult.Performed
        } else {
            EntryDownloadMaintenanceResult.Incomplete(remaining)
        }
    }

    private suspend fun cancelQueuedDownloads(owners: List<Entry>) {
        val ownerIds = owners.mapTo(mutableSetOf(), Entry::id)
        val queued = interaction.queueState.first()
            .flatMap(EntryDownloadQueueGroup::items)
            .filter { it.entryId in ownerIds }
        if (queued.isNotEmpty()) interaction.cancelQueuedDownloads(queued)
    }

    private fun inapplicable(type: EntryType): EntryDownloadMaintenanceResult {
        return inapplicable(setOf(type))
    }

    private fun inapplicable(types: Set<EntryType>) = EntryDownloadMaintenanceResult.Inapplicable(types)
}

private fun Entry.mergeSubject() = EntryMergeSubject(profileId, id)
