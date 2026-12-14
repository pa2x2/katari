package app.katari.entry.interactions.newchapters.backup

import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupSnapshotEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupStateParticipant
import app.katari.entry.interactions.persistence.backup.decodeEntryBackupState
import app.katari.entry.interactions.persistence.backup.entryBackupStateEnvelope
import app.katari.entry.interactions.translate.EntryTranslateFeature
import app.katari.entry.interactions.translation.backup.ENTRY_TRANSLATION_LANGUAGES_BACKUP_SCHEMA_VERSION
import app.katari.entry.interactions.translation.backup.ENTRY_TRANSLATION_LANGUAGES_BACKUP_STATE_ID
import kotlinx.serialization.Serializable
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository
import tachiyomi.domain.library.model.EntryRuleMode

private const val STATE_ID = "entry.new-chapter-modes.backup"
private const val SCHEMA_VERSION = 1

/** An entry's own choices about its new chapters, as lowercase [EntryRuleMode] names by action. */
@Serializable
private data class EntryNewChapterModesSnapshot(val modes: Map<String, String>)

/** What backups made before these choices existed kept of one: whether the series' downloads were translated. */
@Serializable
private data class TranslateDownloadsSnapshot(val translateDownloads: Boolean = false)

internal class EntryNewChaptersBackupParticipant(
    private val modes: EntryNewChapterModesRepository,
) : EntryBackupStateParticipant {
    override val stateId = STATE_ID

    override suspend fun snapshot(event: EntryBackupSnapshotEvent) {
        event.entries.forEach { entry ->
            val own = modes.getByEntryId(entry.id).takeIf { it.isNotEmpty() } ?: return@forEach
            event.contributions.add(
                entry,
                entryBackupStateEnvelope(
                    stateId,
                    SCHEMA_VERSION,
                    EntryNewChapterModesSnapshot.serializer(),
                    EntryNewChapterModesSnapshot(own.mapValues { (_, mode) -> mode.name.lowercase() }),
                ),
            )
        }
    }

    override suspend fun restore(event: EntryBackupRestoreEvent) {
        val restored = event.states.decodeEntryBackupState(
            stateId,
            SCHEMA_VERSION,
            EntryNewChapterModesSnapshot.serializer(),
        )?.modes.orEmpty().mapValues { (_, mode) -> EntryRuleMode.valueOf(mode.uppercase()) }
        val translatedDownloads = event.states.decodeEntryBackupState(
            ENTRY_TRANSLATION_LANGUAGES_BACKUP_STATE_ID,
            ENTRY_TRANSLATION_LANGUAGES_BACKUP_SCHEMA_VERSION,
            TranslateDownloadsSnapshot.serializer(),
        )?.translateDownloads == true
        val translation = EntryTranslateFeature.KIND.id
        val legacy = if (translatedDownloads) mapOf(translation to EntryRuleMode.ALWAYS) else emptyMap()
        (legacy + restored).forEach { (action, mode) -> modes.set(listOf(event.entry.id), action, mode) }
    }
}
