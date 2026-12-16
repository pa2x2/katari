package app.katari.entry.interactions.newchapters.migration

import app.katari.entry.interactions.durable.EntryDurableParticipant
import app.katari.entry.interactions.durable.EntryDurablePayload
import app.katari.entry.interactions.migration.consequence.EntryMigrationDurableEvent
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.domain.entry.migration.MigrationNewChapterModes
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository
import tachiyomi.domain.library.model.EntryRuleMode

/** The source's own choices as lowercase [EntryRuleMode] names by action, captured so a retry never rereads them. */
@Serializable
private data class EntryNewChaptersMigrationPayload(val targetId: Long, val modes: Map<String, String>)

internal class EntryNewChaptersMigrationParticipant(
    private val modes: EntryNewChapterModesRepository,
) : EntryDurableParticipant<EntryMigrationDurableEvent> {
    private val json = Json { ignoreUnknownKeys = true }

    override val id = "entry.migration.new-chapter-modes"

    override suspend fun prepare(event: EntryMigrationDurableEvent): EntryDurablePayload? {
        if (event.chapterStateOnly) return null
        val own = modes.getByEntryId(event.source.id).takeIf { it.isNotEmpty() } ?: return null
        val payload =
            EntryNewChaptersMigrationPayload(event.target.id, own.mapValues { (_, it) -> it.name.lowercase() })
        return EntryDurablePayload(
            schemaVersion = 1,
            value = json.encodeToString(EntryNewChaptersMigrationPayload.serializer(), payload),
        )
    }

    override suspend fun deliver(payload: EntryDurablePayload) {
        require(payload.schemaVersion == 1) {
            "Unsupported new-chapter mode Migration payload ${payload.schemaVersion}"
        }
        val decoded = json.decodeFromString(EntryNewChaptersMigrationPayload.serializer(), payload.value)
        val carried =
            MigrationNewChapterModes(decoded.modes.mapValues { (_, it) -> EntryRuleMode.valueOf(it.uppercase()) })
        val current = MigrationNewChapterModes(modes.getByEntryId(decoded.targetId))
        val migrated = carried.appliedTo(current)
        (migrated.modes - current.modes.keys).forEach { (action, mode) ->
            modes.set(listOf(decoded.targetId), action, mode)
        }
    }
}
