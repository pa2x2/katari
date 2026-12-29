package app.katari.sync.client.restore

import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.replacement.standingReplacement
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.record.FieldStamps
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.clock.HybridTimestamp
import tachiyomi.data.Database

/**
 * What a restore writes although it was removed on some device after the backup was made. It goes again as the rows are
 * recorded, since a removal is newer than the backup, unless the person had it brought back: it then counts as put
 * back at [broughtBackAt], while the rest of it stays as made when the backup was, so an edit made since survives.
 */
internal class RemovedSinceBackup(
    private val database: Database,
    private val broughtBackAt: HybridTimestamp?,
) {
    /** How many titles stay out of the Library. */
    var titlesLeftOut = 0
        private set

    private val broughtBack = HashSet<Pair<String, LocalRef>>()

    /**
     * What the restored row [read] found at [ref] holds, for this device's copy [stored] of its record and the edits
     * [stamps]. The records a row belongs to come before it: a merge comes back with its titles only.
     */
    suspend fun <P : Any> payload(
        kind: SyncedKind<P>,
        ref: LocalRef,
        read: LocalRead.Found<P>,
        stored: RecordState?,
        stamps: FieldStamps,
    ): P {
        if (stored is RecordState.Deleted) {
            val last = stored.tombstone.last
            val at = broughtBackAt?.takeIf { kind.deletionTakesData && stored.tombstone.replacedBy == null }
                ?: return read.build(null, stamps)
            broughtBack += kind.name to ref
            return read.build(last.takeIf { it.isNotEmpty() }?.let(kind::decode), FieldStamps(rewrittenAt = at))
        }
        val previous = stored?.let { kind.decode(it.bytes) }
        val restored = read.build(previous, stamps)
        if (previous == null || kind.isRemoved(restored) ||
            !kind.isRemoved(kind.merge(previous, restored))
        ) {
            return restored
        }
        val leftWithoutOwner = kind !== EntryKind && read.parents.none { (it.kind.name to it.ref) in broughtBack }
        if (leftWithoutOwner || database.standingReplacement(read.key)?.holds == true) return restored
        if (broughtBackAt == null) {
            if (kind === EntryKind) titlesLeftOut++
            return restored
        }
        broughtBack += kind.name to ref
        return kind.kept(restored, broughtBackAt)
    }
}
