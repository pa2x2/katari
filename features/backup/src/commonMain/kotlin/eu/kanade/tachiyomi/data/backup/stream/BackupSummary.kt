package eu.kanade.tachiyomi.data.backup.stream

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupEntry
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * What a backup holds besides its entries, and what checking and restoring it needs to know about them, read without
 * decoding any entry whole.
 *
 * @property metadata the backup without entries, its profiles included without theirs.
 * @property profileEntryCounts the number of entries of each of [Backup.backupProfiles], in that order.
 * @property entrySources the source key of every entry.
 * @property entrySourceKeys every source key an entry refers to: its source, and the source of the entry it is merged
 * into.
 * @property librarySourceCounts how many library entries come from each source, by source key. An entry the backup
 * holds more than once counts once, as restoring combines its copies.
 * @property newestEntryTime the newest time any entry records: when it was added to the library or last favourited,
 * last read, or last updated, in epoch milliseconds; 0 when none records one.
 * @property hasChapters whether any entry has chapters, which a backup can be made without, as it can without history.
 */
internal class BackupSummary(
    val metadata: Backup,
    val topLevelEntryCount: Int,
    val profileEntryCounts: List<Int>,
    val entrySources: Set<Long>,
    val entrySourceKeys: Set<Long>,
    val librarySourceCounts: Map<Long, Int>,
    val newestEntryTime: Long,
    val hasChapters: Boolean,
    val hasHistory: Boolean,
) {
    /**
     * When the backup was made, which restoring it on a synced device stamps its data with (D046). A backup made
     * before [Backup.createdAt] was written was made no earlier than the newest time its entries record, so that time
     * stands in: an edit made after it elsewhere still wins, while nothing the backup holds counts as older than it is.
     */
    val createdAt: Long
        get() = metadata.createdAt.takeIf { it > 0 } ?: newestEntryTime
}

internal class BackupSummaryBuilder {
    private var topLevelEntryCount = 0
    private val profileEntryCounts = mutableMapOf<Int, Int>()
    private val entrySources = hashSetOf<Long>()
    private val entrySourceKeys = hashSetOf<Long>()
    private val topLevelLibraryEntries = hashMapOf<Long, MutableSet<String>>()
    private val profileLibraryEntries = hashMapOf<Long, MutableSet<Pair<Int, String>>>()
    private var newestEntryTime = 0L
    private var hasChapters = false
    private var hasHistory = false

    fun add(entry: EncodedBackupEntry) {
        val profileIndex = entry.profileIndex
        if (profileIndex == null) {
            topLevelEntryCount++
        } else {
            profileEntryCounts[profileIndex] = (profileEntryCounts[profileIndex] ?: 0) + 1
        }

        val summary = entry.decode(EntrySummary.serializer())
        noteTimes(summary.dateAdded, summary.favoriteModifiedAt, summary.lastUpdate, *summary.history.lastRead())
        hasChapters = hasChapters || summary.chapters.isNotEmpty()
        hasHistory = hasHistory || summary.history.isNotEmpty()
        entrySources += summary.source
        entrySourceKeys += summary.source
        if (summary.favorite) {
            if (profileIndex == null) {
                topLevelLibraryEntries.getOrPut(summary.source, ::hashSetOf) += summary.url
            } else {
                profileLibraryEntries.getOrPut(summary.source, ::hashSetOf) += profileIndex to summary.url
            }
        }
        summary.mergeTargetSource?.let(entrySourceKeys::add)
    }

    private fun noteTimes(vararg times: Long?) {
        times.forEach { if (it != null && it > newestEntryTime) newestEntryTime = it }
    }

    private fun List<HistorySummary>.lastRead(): Array<Long?> = map { it.lastRead }.toTypedArray()

    fun build(metadata: Backup) = BackupSummary(
        metadata = metadata,
        topLevelEntryCount = topLevelEntryCount,
        profileEntryCounts = metadata.backupProfiles.indices.map { profileEntryCounts[it] ?: 0 },
        entrySources = entrySources,
        entrySourceKeys = entrySourceKeys,
        // Restore reads only the profiles when there are any, and older backups repeat a profile's entries at the top
        librarySourceCounts = if (metadata.backupProfiles.isEmpty()) {
            topLevelLibraryEntries.mapValues { it.value.size }
        } else {
            profileLibraryEntries.mapValues { it.value.size }
        },
        newestEntryTime = newestEntryTime,
        hasChapters = hasChapters,
        hasHistory = hasHistory,
    )
}

/* The fields of an entry the summary reads, with the numbers of the full classes. */

/** [eu.kanade.tachiyomi.data.backup.models.BackupHistory] */
@Serializable
private class HistorySummary(@ProtoNumber(2) val lastRead: Long = 0)

/** [eu.kanade.tachiyomi.data.backup.models.BackupChapter], of which only the presence counts */
@Serializable
private class ChapterSummary

/** [BackupEntry] */
@Serializable
private class EntrySummary(
    @ProtoNumber(1) val source: Long,
    @ProtoNumber(2) val url: String,
    @ProtoNumber(10) val dateAdded: Long = 0,
    @ProtoNumber(11) val chapters: List<ChapterSummary> = emptyList(),
    @ProtoNumber(14) val favorite: Boolean = true,
    @ProtoNumber(17) val history: List<HistorySummary> = emptyList(),
    @ProtoNumber(20) val favoriteModifiedAt: Long? = null,
    @ProtoNumber(26) val mergeTargetSource: Long? = null,
    @ProtoNumber(33) val lastUpdate: Long = 0,
)
