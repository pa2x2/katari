package app.katari.sync.client.kind.merge

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.idOr
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.capture.CaptureTrigger.Event
import app.katari.sync.client.capture.CaptureTrigger.Field
import app.katari.sync.client.capture.CaptureTrigger.Owner
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.merge.latest
import app.katari.sync.client.record.FieldStamps
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.RecordRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.records.RecordKeys
import app.katari.sync.records.payload.Stamped

/**
 * Members of merges the person made, and titles the person added to merges a source made, keyed by the member entry's
 * key. Local ref: `[profile_id, entry_id]`. The places a source gave, its merged entry's own and those of the titles it
 * lists, are derived on every device from its own refreshes and never sync (`sync_local_rows.mergeMemberRows`).
 */
object MergeMemberKind : SyncedKind<MergeMemberPayload>(
    "merge.member",
    1,
    MergeMemberPayload.serializer(),
    Absence.REMOVED_FLAG,
) {
    override val capture = listOf(
        CaptureTrigger("merged_entries", Event.INSERT, listOf("NEW.profile_id", "NEW.entry_id")),
        CaptureTrigger(
            "merged_entries",
            Event.UPDATE,
            listOf("NEW.profile_id", "NEW.entry_id"),
            fields = listOf(Field(2, "target_entry_id"), Field(3, "position"), Field(5, "swapped_entry_id")),
        ),
        CaptureTrigger(
            "merged_entries",
            Event.DELETE,
            listOf("OLD.profile_id", "OLD.entry_id"),
            owners = listOf(Owner.entry(), Owner.entry("target_entry_id")),
        ),
    )

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<MergeMemberPayload> {
        val row = reads.database.sync_local_rowsQueries.mergeMemberRows(ref.long(0), listOf(ref.long(1)))
            .awaitAsOneOrNull()
            ?.takeUnless { it.given_by_source }
            ?: return LocalRead.Missing
        val memberKey = reads.keyOnEveryDevice(row.entry_id) ?: return LocalRead.NotSynced
        val targetKey = reads.keyOnEveryDevice(row.target_entry_id) ?: return LocalRead.NotSynced
        val swappedKey = row.swapped_entry_id?.let { reads.keyOnEveryDevice(it) }
        return LocalRead.Found(
            key = RecordKeys.derive(name, memberKey),
            parents = listOf(
                RecordRef(EntryKind, EntryKind.ref(row.entry_id)),
                RecordRef(EntryKind, EntryKind.ref(row.target_entry_id)),
            ),
        ) { previous, stamps ->
            MergeMemberPayload(
                memberKey = memberKey,
                target = stamps.field(2, targetKey, previous?.target),
                position = stamps.field(3, row.position, previous?.position),
                removed = stamps.field(4, false, previous?.removed),
                swappedWith = stamps.field(5, swappedKey, previous?.swappedWith),
            )
        }
    }

    /** The app dissolves the merges of titles it is about to delete, which would otherwise be captured as undone. */
    override suspend fun wentWithOwner(reads: LocalReads, ref: LocalRef) = reads.entryKey(ref.long(1)) == null

    override fun entryKeyOf(payload: MergeMemberPayload) = payload.memberKey

    override fun withoutRow(previous: MergeMemberPayload, stamps: FieldStamps) =
        previous.copy(removed = stamps.field(4, true, previous.removed))

    /** [payload] with its place in the merge edited now, so it outweighs the removal it was kept from. */
    internal fun kept(payload: MergeMemberPayload, at: HybridTimestamp) = payload.copy(
        target = Stamped(payload.target.value, at),
        position = Stamped(payload.position.value, at),
        removed = Stamped(payload.removed.value, at),
    )

    override fun merge(local: MergeMemberPayload, incoming: MergeMemberPayload) = local.copy(
        target = latest(local.target, incoming.target),
        position = latest(local.position, incoming.position),
        removed = latest(local.removed, incoming.removed),
        swappedWith = latest(local.swappedWith, incoming.swappedWith),
    )

    /**
     * Only sees that the titles the record names are here: where a title goes depends on the records of the others in
     * its merge, so [arrangeMerges] writes the rows once every record written together with this one is stored.
     */
    override suspend fun apply(writes: LocalWrites, key: String, payload: MergeMemberPayload): ApplyOutcome {
        val entryId = writes.entryId(payload.memberKey).idOr { return it }
        if (!payload.removed.value) {
            val _ = writes.entryId(payload.target.value).idOr { return it }
        }
        writes.afterRecords(name, cause = key) { writes.arrangeMerges() }
        val profileId = writes.database.sync_applyQueries.entryProfile(entryId).awaitAsOne()
        return ApplyOutcome.Applied(LocalRef.of(profileId, entryId))
    }
}
