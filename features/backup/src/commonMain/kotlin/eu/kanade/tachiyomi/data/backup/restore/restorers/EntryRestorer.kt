package eu.kanade.tachiyomi.data.backup.restore.restorers

import app.katari.entry.interactions.persistence.backup.EntryBackupFeature
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreFinalization
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreSession
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupChapterGroup
import eu.kanade.tachiyomi.data.backup.models.BackupEntry
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.compatibility.featureStatesWithLegacyFallback
import eu.kanade.tachiyomi.data.backup.models.compatibility.normalizeLegacyViewerFlags
import eu.kanade.tachiyomi.source.entry.ChapterCounts
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.query.chunkedForSqlQuery
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterGroup
import tachiyomi.domain.entry.repository.ChapterGroupExpansionRepository
import tachiyomi.domain.entry.repository.EntryChapterGroupRepository
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.repository.MergedMemberExpansionRepository
import tachiyomi.domain.entry.service.nextupdate.FetchInterval
import tachiyomi.domain.history.interactor.UpsertHistory
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryUpdate
import tachiyomi.domain.history.model.activity.HistoryActivitySegmentSnapshot
import tachiyomi.domain.history.model.activity.HistoryActivitySessionSnapshot
import tachiyomi.domain.history.model.activity.HistoryActivitySnapshot
import tachiyomi.domain.history.model.activity.HistoryCompletionCause
import tachiyomi.domain.history.model.activity.HistoryCompletionSnapshot
import tachiyomi.domain.history.repository.HistoryActivityBackupRepository
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.domain.library.update.repository.LibraryUpdateRulesRepository
import java.util.Date
import kotlin.math.max
import kotlin.time.Clock

@Inject
class EntryRestorer(
    private val handler: DatabaseHandler,
    private val getCategories: GetCategories,
    private val entryRepository: EntryRepository,
    private val entryChapterRepository: EntryChapterRepository,
    private val entryBackupFeature: EntryBackupFeature,
    private val upsertHistory: UpsertHistory,
    private val historyRepository: HistoryRepository,
    private val activityBackupRepository: HistoryActivityBackupRepository,
    private val fetchInterval: FetchInterval,
    private val updateRulesRepository: LibraryUpdateRulesRepository,
    private val mergedMemberExpansionRepository: MergedMemberExpansionRepository,
    private val chapterGroupExpansionRepository: ChapterGroupExpansionRepository,
    private val entryChapterGroupRepository: EntryChapterGroupRepository,
) {

    private val timeZone = TimeZoneContext.System.currentTimeZone()
    private var now = Clock.System.now().toLocalDateTime(timeZone)
    private var currentFetchWindow = fetchInterval.getWindow(now.date, timeZone)
    private val restoredTypesByProfile = linkedMapOf<Long, MutableSet<EntryType>>()

    init {
        now = Clock.System.now().toLocalDateTime(timeZone)
        currentFetchWindow = fetchInterval.getWindow(now.date, timeZone)
    }

    suspend fun restore(
        session: EntryBackupRestoreSession,
        profileId: Long,
        backupEntry: BackupEntry,
        backupCategories: List<BackupCategory>,
    ) {
        handler.await(inTransaction = true) {
            val dbEntry = findExistingEntry(profileId, backupEntry)
            val entry = backupEntry.toEntry().copy(profileId = profileId)
            val restoredEntry = if (dbEntry == null) {
                entry.copy(id = entryRepository.insert(entry, profileId)).also {
                    entries_placeholder_detailsQueries.noteRestoredStandIns(it.id)
                }
            } else {
                restoreExistingEntry(profileId, entry, dbEntry)
            }

            val normalizedEntry = backupEntry.normalizeLegacyViewerFlags(restoredEntry)
            restoreEntryDetails(
                session = session,
                profileId = profileId,
                entry = normalizedEntry,
                backupEntry = backupEntry,
                backupCategories = backupCategories,
            )
            restoredTypesByProfile.getOrPut(profileId, ::linkedSetOf) += normalizedEntry.type
        }
    }

    suspend fun finalizeFeatureRestore(
        session: EntryBackupRestoreSession,
        destinationProfileId: Long,
    ): EntryBackupRestoreFinalization {
        return entryBackupFeature.finalizeRestore(
            session,
            destinationProfileId,
            restoredTypesByProfile.remove(destinationProfileId).orEmpty(),
        )
    }

    private suspend fun findExistingEntry(profileId: Long, backupEntry: BackupEntry): Entry? {
        return entryRepository.getEntryByUrlAndSourceId(
            backupEntry.url,
            backupEntry.source,
            backupEntry.type,
            profileId,
        )
    }

    private suspend fun restoreExistingEntry(profileId: Long, entry: Entry, dbEntry: Entry): Entry {
        val merged = entry.restoredOnto(dbEntry)
        val _ = entryRepository.update(merged, profileId)
        return merged
    }

    private suspend fun restoreEntryDetails(
        session: EntryBackupRestoreSession,
        profileId: Long,
        entry: Entry,
        backupEntry: BackupEntry,
        backupCategories: List<BackupCategory>,
    ) {
        restoreCategories(profileId, entry, backupEntry.categories, backupCategories)
        restoreChapterGroups(entry, backupEntry.chapterGroups)
        restoreChapters(entry, backupEntry.chapters)
        restoreHistory(entry, backupEntry.history)
        restoreActivity(profileId, entry, backupEntry)
        backupEntry.updateMode?.let { mode ->
            updateRulesRepository.setEntryMode(listOf(entry.id), EntryRuleMode.valueOf(mode.uppercase()))
        }
        if (backupEntry.mergeMemberExpanded) {
            mergedMemberExpansionRepository.setExpanded(entry.id, expanded = true)
        }
        backupEntry.expandedChapterGroups.forEach { key ->
            chapterGroupExpansionRepository.setExpanded(ChapterGroupId.fromStoredKey(entry.id, key), expanded = true)
        }
        entryBackupFeature.restore(
            session = session,
            profileId = profileId,
            entry = entry,
            states = backupEntry.featureStatesWithLegacyFallback(entry),
        )
        val withInterval = fetchInterval.update(entry, now, timeZone, currentFetchWindow).let { updated ->
            // A next update still ahead was worked out from the chapters the backup came from.
            backupEntry.nextUpdate.takeIf { it >= currentFetchWindow.first }
                ?.let { updated.copy(nextUpdate = it) }
                ?: updated
        }
        val _ = entryRepository.update(withInterval, profileId)
    }

    private suspend fun restoreCategories(
        profileId: Long,
        entry: Entry,
        categories: List<Long>,
        backupCategories: List<BackupCategory>,
    ) {
        val dbCategories = getCategories.awaitForProfile(profileId)
        val dbCategoriesByName = dbCategories.associateBy { it.name }
        val backupCategoriesByOrder = backupCategories.associateBy { it.order }

        val entryCategoriesToUpdate = categories.mapNotNull { backupCategoryOrder ->
            backupCategoriesByOrder[backupCategoryOrder]?.let { backupCategory ->
                dbCategoriesByName[backupCategory.name]?.let { dbCategory ->
                    Pair(entry.id, dbCategory.id)
                }
            }
        }

        if (entryCategoriesToUpdate.isNotEmpty()) {
            handler.await(inTransaction = true) {
                entries_categoriesQueries.deleteByEntryId(
                    profileId,
                    entry.id,
                )
                entryCategoriesToUpdate.forEach { (entryId, categoryId) ->
                    entries_categoriesQueries.insert(
                        profileId,
                        entryId,
                        categoryId,
                    )
                }
            }
        }
    }

    /** Groups the device already has came from a refresh, which is at least as recent as the backup's. */
    private suspend fun restoreChapterGroups(entry: Entry, backupGroups: List<BackupChapterGroup>) {
        if (backupGroups.isEmpty() || entryChapterGroupRepository.getByEntryId(entry.id).isNotEmpty()) return
        entryChapterGroupRepository.replace(
            entryId = entry.id,
            groups = backupGroups.distinctBy { it.key }.mapIndexed { position, group ->
                EntryChapterGroup(entryId = entry.id, key = group.key, title = group.title, position = position)
            },
        )
    }

    private suspend fun restoreChapters(entry: Entry, backupChapters: List<BackupChapter>) {
        val dbChapters = entryChapterRepository.getChaptersByEntryIdAwait(entry.id)
        val groupPositions = entryChapterGroupRepository.getByEntryId(entry.id).associate { it.key to it.position }
        val storedUrls = dbChapters.mapTo(HashSet(), EntryChapter::url)
        val restored = entryChapterRepository.insertOrUpdate(
            restoredChapters(entry.id, backupChapters, dbChapters, groupPositions),
        )
        // A backup made where sync had created chapters from records without their details holds those stand-ins
        val created = restored.filter { it.url !in storedUrls }.map(EntryChapter::id)
        handler.await {
            created.chunkedForSqlQuery().forEach { chapters_placeholder_detailsQueries.noteRestoredStandIns(it) }
        }
    }

    private suspend fun restoreHistory(entry: Entry, backupHistory: List<BackupHistory>) {
        if (backupHistory.isEmpty()) return
        val existingHistoryByChapterId = historyRepository.getHistoryByEntryId(entry.id)
            .associateBy { it.chapterId }
        // A duplicated chapter is backed up once per copy, so merging each copy against the stored row separately
        // would add its reading time more than once.
        backupHistory.groupBy { it.url }.forEach { (url, copies) ->
            val chapter = entryChapterRepository.getChapterByUrlAndEntryId(url, entry.id)
                ?: return@forEach
            val history = BackupHistory(
                url = url,
                lastRead = copies.maxOf { it.lastRead },
                readDuration = copies.sumOf { it.readDuration },
            )
            upsertHistory.await(history.mergeWith(chapter.id, existingHistoryByChapterId[chapter.id]))
        }
    }

    private suspend fun restoreActivity(profileId: Long, entry: Entry, backupEntry: BackupEntry) {
        if (
            backupEntry.activitySessions.isEmpty() &&
            backupEntry.activityCompletions.isEmpty() &&
            backupEntry.statisticsEpoch == null
        ) {
            return
        }

        val chapterUrls = buildSet {
            backupEntry.activitySessions.forEach { session ->
                session.segments.mapNotNullTo(this) { it.chapterUrl }
            }
            backupEntry.activityCompletions.mapNotNullTo(this) { it.chapterUrl }
        }
        val chapterIdsByUrl = buildMap {
            chapterUrls.forEach { url ->
                put(url, entryChapterRepository.getChapterByUrlAndEntryId(url, entry.id)?.id)
            }
        }
        val snapshot = HistoryActivitySnapshot(
            sessions = backupEntry.activitySessions.map { session ->
                HistoryActivitySessionSnapshot(
                    sessionId = session.sessionId,
                    startedAtEpochMillis = session.startedAt,
                    endedAtEpochMillis = session.endedAt,
                    durationMillis = session.duration,
                    lastSequence = session.lastSequence,
                    segments = session.segments.map { segment ->
                        HistoryActivitySegmentSnapshot(
                            chapterId = segment.chapterUrl?.let(chapterIdsByUrl::get),
                            chapterUrl = segment.chapterUrl?.takeIf { chapterIdsByUrl[it] == null },
                            localDate = segment.localDate,
                            timeZoneId = segment.timeZoneId,
                            startedAtEpochMillis = segment.startedAt,
                            endedAtEpochMillis = segment.endedAt,
                            durationMillis = segment.duration,
                        )
                    },
                )
            },
            completions = backupEntry.activityCompletions.mapNotNull { completion ->
                val cause = HistoryCompletionCause.entries.firstOrNull {
                    it.storageValue == completion.cause
                } ?: return@mapNotNull null
                HistoryCompletionSnapshot(
                    eventId = completion.eventId,
                    chapterId = completion.chapterUrl?.let(chapterIdsByUrl::get),
                    chapterUrl = completion.chapterUrl?.takeIf { chapterIdsByUrl[it] == null },
                    sessionId = completion.sessionId,
                    occurredAtEpochMillis = completion.occurredAt,
                    localDate = completion.localDate,
                    timeZoneId = completion.timeZoneId,
                    cause = cause,
                )
            },
        )
        activityBackupRepository.restoreActivity(entry.id, snapshot)
        backupEntry.statisticsEpoch?.let { epoch ->
            activityBackupRepository.restoreStatisticsEpoch(profileId, epoch)
        }
    }
}

internal fun BackupHistory.mergeWith(chapterId: Long, existingHistory: History?): HistoryUpdate {
    val existingReadAt = existingHistory?.readAt?.time ?: 0L
    val existingDuration = existingHistory?.readDuration ?: 0L
    return HistoryUpdate(
        chapterId = chapterId,
        readAt = Date(max(lastRead, existingReadAt)),
        sessionReadDuration = max(readDuration, existingDuration) - existingDuration,
    )
}

/**
 * The backup's entry restored onto [dbEntry], the same entry already stored. The backup's own settings, such as notes
 * and reader flags, replace the stored ones. Source details stay as stored, unless only the backup holds fetched
 * ones. Nothing in the library is taken away: favorites and pins from either side are kept, the earlier date added
 * wins, and memo keys from both are kept, the stored ones winning.
 */
internal fun Entry.restoredOnto(dbEntry: Entry): Entry {
    val details = if (dbEntry.initialized || !initialized) dbEntry else this
    return copy(
        id = dbEntry.id,
        favorite = favorite || dbEntry.favorite,
        libraryPinned = libraryPinned || dbEntry.libraryPinned,
        dateAdded = listOf(dateAdded, dbEntry.dateAdded).filter { it > 0 }.minOrNull() ?: 0L,
        title = details.title,
        author = details.author,
        artist = details.artist,
        description = details.description,
        genre = details.genre,
        status = details.status,
        thumbnailUrl = details.thumbnailUrl,
        backgroundUrl = details.backgroundUrl ?: dbEntry.backgroundUrl ?: backgroundUrl,
        contentRating = details.contentRating ?: dbEntry.contentRating ?: contentRating,
        suggestedReadingMode = details.suggestedReadingMode ?: dbEntry.suggestedReadingMode ?: suggestedReadingMode,
        alternativeTitles = details.alternativeTitles.ifEmpty {
            dbEntry.alternativeTitles.ifEmpty { alternativeTitles }
        },
        language = details.language ?: dbEntry.language ?: language,
        originalLanguage = details.originalLanguage ?: dbEntry.originalLanguage ?: originalLanguage,
        singleChapter = details.singleChapter,
        length = details.length ?: dbEntry.length ?: length,
        rating = details.rating ?: dbEntry.rating ?: rating,
        counts = details.counts,
        facts = details.facts.ifEmpty { dbEntry.facts.ifEmpty { facts } },
        links = details.links.ifEmpty { dbEntry.links.ifEmpty { links } },
        coverLastModified = details.coverLastModified,
        updateStrategy = details.updateStrategy,
        initialized = initialized || dbEntry.initialized,
        memo = JsonObject(memo + dbEntry.memo),
        // A merged entry's listing is restored only onto a merged entry; one the device knows only from browsing
        // becomes one, unless it already holds chapters or members of its own
        mergedBySource = mergedBySource || dbEntry.mergedBySource,
        downloadTitle = dbEntry.downloadTitle ?: downloadTitle,
    )
}

/**
 * The chapters to write when restoring [backupChapters] onto entry [entryId], which already holds [dbChapters].
 * A chapter already stored keeps its source details and gains the backup's read and bookmark state; one restored anew
 * takes its group's position from [groupPositions], the entry's stored groups, and is ungrouped when its group isn't one.
 */
internal fun restoredChapters(
    entryId: Long,
    backupChapters: List<BackupChapter>,
    dbChapters: List<EntryChapter>,
    groupPositions: Map<String, Int> = emptyMap(),
): List<EntryChapter> {
    val dbChaptersByUrl = dbChapters.associateBy { it.url }

    // A duplicated chapter is backed up once per copy; writing each copy would let the last one decide its state.
    val restored = backupChapters
        .map { it.toEntryChapter(entryId) }
        .map { chapter ->
            val position = chapter.groupKey?.let(groupPositions::get)
            chapter.copy(groupKey = chapter.groupKey.takeIf { position != null }, groupPosition = position)
        }
        .groupBy { it.url }
        .map { (_, copies) ->
            copies.reduce { kept, other ->
                kept.copy(read = kept.read || other.read, bookmark = kept.bookmark || other.bookmark)
            }
        }

    return restored.mapNotNull { chapter ->
        val dbChapter = dbChaptersByUrl[chapter.url]
            ?: return@mapNotNull chapter

        if (chapter.forComparison() == dbChapter.forComparison()) {
            return@mapNotNull null
        }

        chapter
            .copyFrom(dbChapter)
            .copy(
                id = dbChapter.id,
                read = chapter.read || dbChapter.read,
                bookmark = chapter.bookmark || dbChapter.bookmark,
            )
    }
}

private fun EntryChapter.forComparison() =
    copy(id = 0L, entryId = 0L, dateFetch = 0L, dateUpload = 0L, counts = ChapterCounts())
