package app.katari.entry.interactions.download

import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.serialization.Serializable
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

/** Feature-owned boundary for download storage maintenance outside normal download actions. */
interface EntryDownloadMaintenanceFeature {
    fun invalidateCaches(): EntryDownloadMaintenanceResult

    fun renameSource(
        oldSource: UnifiedSource,
        newSource: UnifiedSource,
    ): EntryDownloadMaintenanceResult

    suspend fun renameEntry(
        entry: Entry,
        newTitle: String,
    ): EntryDownloadMaintenanceResult

    /** Whether [removeEntryDownloads] would delete anything now. */
    suspend fun inspectEntry(entry: Entry): EntryDownloadMaintenanceInspection

    /**
     * How many downloaded chapters could be deleted once [entries] left their library: those a title in another
     * library also has stay, and so do local titles' files, which are the titles themselves.
     */
    suspend fun downloadsLeavingWith(entries: List<Entry>): Int

    /** Deletes what is downloaded and queued of [entry], except files a title in another library also has. */
    suspend fun removeEntryDownloads(entry: Entry): EntryDownloadMaintenanceResult

    /** Captures concrete download owners before another feature can change Merge membership. */
    suspend fun prepareRemoval(entry: Entry): EntryDownloadRemovalPreparation

    /**
     * Moves the downloads of [from] to [to], the same series elsewhere, for the chapters both have: [chapters] pairs
     * each chapter of [from] with the one of [to] that is the same. Downloads of other chapters stay with [from].
     */
    suspend fun moveDownloads(
        from: Entry,
        to: Entry,
        chapters: List<Pair<EntryChapter, EntryChapter>>,
    ): EntryDownloadMaintenanceResult

    /**
     * Deletes the downloads of the captured owners only, and verifies that those owners report none anymore. An owner
     * that left its library since keeps files another title still needs.
     */
    suspend fun applyRemoval(plan: EntryDownloadRemovalPlan): EntryDownloadMaintenanceResult
}

@Serializable
data class EntryDownloadRemovalPlan(val owners: List<Entry>)

sealed interface EntryDownloadRemovalPreparation {
    data class Prepared(val plan: EntryDownloadRemovalPlan) : EntryDownloadRemovalPreparation
    data object NothingToRemove : EntryDownloadRemovalPreparation
    data class Inapplicable(val type: EntryType) : EntryDownloadRemovalPreparation
}

sealed interface EntryDownloadMaintenanceResult {
    data object Performed : EntryDownloadMaintenanceResult

    /** Aggregate maintenance had no Download providers to visit. */
    data object NoParticipants : EntryDownloadMaintenanceResult

    data class Inapplicable(
        val types: Set<EntryType>,
    ) : EntryDownloadMaintenanceResult

    data class Incomplete(
        val remainingOwners: List<Entry>,
    ) : EntryDownloadMaintenanceResult
}

sealed interface EntryDownloadMaintenanceInspection {
    data object HasDownloads : EntryDownloadMaintenanceInspection

    data object NoDownloads : EntryDownloadMaintenanceInspection

    data class Inapplicable(
        val type: EntryType,
    ) : EntryDownloadMaintenanceInspection
}
