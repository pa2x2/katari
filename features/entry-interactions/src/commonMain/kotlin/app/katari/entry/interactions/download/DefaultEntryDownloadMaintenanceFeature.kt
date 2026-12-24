package app.katari.entry.interactions.download

import app.katari.entry.interactions.download.host.EntryOtherProfile
import app.katari.entry.interactions.download.host.EntryOtherProfiles
import app.katari.entry.interactions.download.maintenance.SharedEntryDownloads
import app.katari.entry.interactions.merge.EntryMergeDownloadOwnershipProjection
import app.katari.entry.interactions.merge.EntryMergeSubject
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.first
import tachiyomi.domain.download.model.DownloadSharing
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID

internal class DefaultEntryDownloadMaintenanceFeature(
    private val types: Set<EntryType>,
    private val interaction: EntryDownloadInteraction,
    private val runtime: EntryDownloadRuntimeFeature,
    private val ownership: EntryMergeDownloadOwnershipProjection,
    private val shared: SharedEntryDownloads,
    private val otherProfiles: EntryOtherProfiles,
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

    override suspend fun sharing(entries: List<Entry>): DownloadSharing {
        val downloaded = downloadCounts(entries).keys
        if (downloaded.isEmpty()) return DownloadSharing.None
        val others = otherProfiles.get()
        return others.sharing(downloaded.flatMap { shared.inLibraries(it) })
    }

    override suspend fun downloadsLeavingWith(entries: List<Entry>): EntryLeavingDownloads {
        val counts = downloadCounts(entries)
        if (counts.isEmpty()) return EntryLeavingDownloads(deletable = 0, staying = 0, sharing = DownloadSharing.None)
        val others = otherProfiles.get()
        val lockedIds = others.filter(EntryOtherProfile::isLocked).map(EntryOtherProfile::id)
        val leaving = entries.mapTo(HashSet(), Entry::id)
        val keepers = counts.mapValues { (entry, _) ->
            shared.inLibraries(entry).filter { it.id !in leaving && it.profileId !in lockedIds }
        }
        return EntryLeavingDownloads(
            deletable = counts.filterKeys { keepers.getValue(it).isEmpty() }.values.sum(),
            staying = counts.filterKeys { entry ->
                keepers.getValue(entry).any { it.profileId != entry.profileId }
            }.values.sum(),
            sharing = others.sharing(keepers.values.flatten()),
        )
    }

    /** Those of [entries] with downloads and how many each has, without local titles, whose files are the titles. */
    private suspend fun downloadCounts(entries: List<Entry>): Map<Entry, Int> {
        val counts = runtime.downloadCounts(entries.filter { it.source != LOCAL_SOURCE_ID })
        return entries.associateWith { counts[it.id] ?: 0 }.filterValues { it > 0 }
    }

    private fun List<EntryOtherProfile>.sharing(titles: List<Entry>): DownloadSharing {
        val withTitles = titles.mapTo(HashSet(), Entry::profileId)
        return DownloadSharing(
            profiles = filter { !it.isLocked && it.id in withTitles }.map(EntryOtherProfile::name),
            anyLocked = any(EntryOtherProfile::isLocked),
        )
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
