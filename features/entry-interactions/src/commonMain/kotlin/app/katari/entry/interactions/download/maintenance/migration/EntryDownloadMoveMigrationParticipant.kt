package app.katari.entry.interactions.download.maintenance.migration

import app.katari.entry.interactions.download.EntryDownloadMaintenanceFeature
import app.katari.entry.interactions.durable.EntryDurableParticipant
import app.katari.entry.interactions.durable.EntryDurablePayload
import app.katari.entry.interactions.migration.EntryMigrationOption
import app.katari.entry.interactions.migration.consequence.EntryMigrationDurableEvent
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository

/** Takes a series' downloads along when it moves as the same series ([EntryMigrationOption.SAME_SERIES]). */
internal class EntryDownloadMoveMigrationParticipant(
    private val feature: () -> EntryDownloadMaintenanceFeature,
    private val entryRepository: EntryRepository,
    private val chapterRepository: EntryChapterRepository,
) : EntryDurableParticipant<EntryMigrationDurableEvent> {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    override val id = "entry.migration.download-move"

    override suspend fun prepare(event: EntryMigrationDurableEvent): EntryDurablePayload? {
        if (EntryMigrationOption.SAME_SERIES !in event.selectedOptions) return null
        val chapters = event.childMatches
            .mapNotNull { match -> match.source?.let { ChapterMove(it.id, match.target.id) } }
            // A download can only go to one of the target's versions of its chapter
            .distinctBy(ChapterMove::fromId)
        if (chapters.isEmpty()) return null
        val payload = DownloadMove(event.source.profileId, event.source.id, event.target.id, chapters)
        return EntryDurablePayload(schemaVersion = 1, value = json.encodeToString(payload))
    }

    override suspend fun deliver(payload: EntryDurablePayload) {
        require(payload.schemaVersion == 1) { "Unsupported download move payload ${payload.schemaVersion}" }
        val move = json.decodeFromString<DownloadMove>(payload.value)
        val from = entryRepository.getEntryById(move.fromEntryId, move.profileId) ?: return
        val to = entryRepository.getEntryById(move.toEntryId, move.profileId) ?: return
        val chapters = move.chapters.mapNotNull { chapter ->
            val former = chapterRepository.getChapterById(chapter.fromId) ?: return@mapNotNull null
            val current = chapterRepository.getChapterById(chapter.toId) ?: return@mapNotNull null
            former to current
        }
        val _ = feature().moveDownloads(from, to, chapters)
    }

    @Serializable
    private class DownloadMove(
        val profileId: Long,
        val fromEntryId: Long,
        val toEntryId: Long,
        val chapters: List<ChapterMove>,
    )

    @Serializable
    private class ChapterMove(val fromId: Long, val toId: Long)
}
