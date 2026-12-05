package app.katari.entry.interactions.merge.backup

import app.katari.entry.interactions.merge.EntryMergeBackupIdentity
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreFinalizingEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreIssue
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreSessionStateKey
import app.katari.entry.interactions.persistence.backup.EntryBackupSnapshotEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupStateParticipant
import app.katari.entry.interactions.persistence.backup.decodeEntryBackupState
import app.katari.entry.interactions.persistence.backup.entryBackupStateEnvelope
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry

/** Listings restore once every listed title exists, so they queue during restore and apply when it ends. */
internal class EntryMergeSourceListingBackupParticipant(
    private val listings: () -> EntryMergeSourceListingBackup,
) : EntryBackupStateParticipant {
    override val stateId = ENTRY_MERGE_SOURCE_LISTING_BACKUP_STATE_ID

    override suspend fun companionEntries(profileId: Long, entries: List<Entry>): List<Entry> =
        listings().companions(profileId, entries)

    override suspend fun snapshot(event: EntryBackupSnapshotEvent) {
        val states = listings().snapshot(event.profileId, event.entries)
        event.entries.forEach { entry ->
            val state = states[entry.id] ?: return@forEach
            event.contributions.add(
                entry,
                entryBackupStateEnvelope(
                    stateId,
                    ENTRY_MERGE_SOURCE_LISTING_BACKUP_SCHEMA_VERSION,
                    EntryMergeSourceListingBackupState.serializer(),
                    state,
                ),
            )
        }
    }

    override suspend fun restore(event: EntryBackupRestoreEvent) {
        val state = event.states.decodeEntryBackupState(
            stateId,
            ENTRY_MERGE_SOURCE_LISTING_BACKUP_SCHEMA_VERSION,
            EntryMergeSourceListingBackupState.serializer(),
        ) ?: return
        val pending = event.session.state(SESSION_STATE_KEY, ::PendingListings)
        val root = EntryMergeBackupIdentity(event.entry.source, event.entry.url, event.entry.type)
        pending.listings.getOrPut(event.profileId to event.entry.type, ::linkedMapOf)[root] =
            state.listing.map { it.withLocalSourceKey(event.session.sourceKeys) }
        pending.titles[root] = event.entry.displayTitle
    }

    override suspend fun finalizeRestore(event: EntryBackupRestoreFinalizingEvent) {
        val pending = event.session.stateOrNull(SESSION_STATE_KEY) ?: return
        val restored = pending.listings.remove(event.profileId to event.type).orEmpty()
        if (pending.listings.isEmpty()) {
            val _ = event.session.remove(SESSION_STATE_KEY)
        }
        if (restored.isEmpty()) return
        listings().restore(event.profileId, restored).forEach { root ->
            event.issues.add(
                EntryBackupRestoreIssue(
                    participantId = stateId,
                    description = "${pending.titles.getValue(root)}: the titles its source lists weren't restored " +
                        "inside it; they join it when it next updates",
                ),
            )
        }
    }
}

private class PendingListings(
    val listings:
    MutableMap<Pair<Long, EntryType>, LinkedHashMap<EntryMergeBackupIdentity, List<EntryMergeBackupIdentity>>> =
        linkedMapOf(),
    val titles: MutableMap<EntryMergeBackupIdentity, String> = linkedMapOf(),
)

private val SESSION_STATE_KEY = EntryBackupRestoreSessionStateKey<PendingListings>("entry.merge.source-listing.restore")
