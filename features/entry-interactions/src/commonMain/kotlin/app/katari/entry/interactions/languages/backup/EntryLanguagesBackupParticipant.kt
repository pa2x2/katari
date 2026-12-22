package app.katari.entry.interactions.languages.backup

import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupSnapshotEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupStateParticipant
import app.katari.entry.interactions.persistence.backup.decodeEntryBackupState
import app.katari.entry.interactions.persistence.backup.entryBackupStateEnvelope
import kotlinx.serialization.Serializable
import tachiyomi.domain.entry.repository.EntryLanguageRepository

private const val STATE_ID = "entry.language-choices.backup"
private const val SCHEMA_VERSION = 1

/** Whether each language the person chose about for an entry is hidden. */
@Serializable
private data class EntryLanguageChoicesSnapshot(val hidden: Map<String, Boolean>)

internal class EntryLanguagesBackupParticipant(
    private val languages: EntryLanguageRepository,
) : EntryBackupStateParticipant {
    override val stateId = STATE_ID

    override suspend fun snapshot(event: EntryBackupSnapshotEvent) {
        val choices = languages.getChoices(event.entries.map { it.id })
        event.entries.forEach { entry ->
            val hidden = choices[entry.id] ?: return@forEach
            event.contributions.add(
                entry,
                entryBackupStateEnvelope(
                    stateId,
                    SCHEMA_VERSION,
                    EntryLanguageChoicesSnapshot.serializer(),
                    EntryLanguageChoicesSnapshot(hidden),
                ),
            )
        }
    }

    override suspend fun restore(event: EntryBackupRestoreEvent) {
        val restored = event.states.decodeEntryBackupState(
            stateId,
            SCHEMA_VERSION,
            EntryLanguageChoicesSnapshot.serializer(),
        ) ?: return
        languages.setChoices(listOf(event.entry.id), restored.hidden)
    }
}
