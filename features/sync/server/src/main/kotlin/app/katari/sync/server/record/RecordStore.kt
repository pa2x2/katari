package app.katari.sync.server.record

import app.katari.sync.protocol.record.RecordEnvelope
import app.katari.sync.protocol.record.SequencedRecord

/** Each account's newest record copies, its sequence and the changes it has applied. */
interface RecordStore {
    /** The newest sequence given out in the account, 0 before its first write. */
    fun sequence(accountId: Long): Long

    /** Records [sequence], past the current one, as the newest given out in the account. */
    fun advanceSequenceTo(accountId: Long, sequence: Long)

    /** The highest sequence of a deletion marker dropped from the account, 0 if none was. */
    fun markersDroppedThrough(accountId: Long): Long

    fun raiseMarkersDroppedThrough(accountId: Long, through: Long)

    /** The sequences of the stored copies of [keys], by key, leaving out the keys the account holds no copy of. */
    fun sequencesOf(accountId: Long, keys: Collection<String>): Map<String, Long>

    /** The stored copies of [keys], deletion markers included, leaving out the keys the account holds no copy of. */
    fun copiesOf(accountId: Long, keys: Collection<String>): List<SequencedRecord>

    /** The sequences the changes were stored with, by change id, leaving out the changes the account has no record of. */
    fun appliedChanges(accountId: Long, changeIds: Collection<String>): Map<String, Long>

    /**
     * Stores [record] as the copy of its key, with the files it lists, remembers its change as applied, and records
     * [chain] as the account's history chain at [sequence]. [replacing] says the account holds a copy of the key
     * already, whose listed files are dropped with it.
     */
    fun write(accountId: Long, record: RecordEnvelope, sequence: Long, chain: ByteArray, replacing: Boolean)

    /** The account's history chain at [sequence], or null when it is not kept. */
    fun chainAt(accountId: Long, sequence: Long): ByteArray?

    /**
     * Stored copies with sequences in ([after], [through]], in sequence order, leaving out the deletion markers at or
     * before [markersAfter].
     */
    fun page(accountId: Long, after: Long, through: Long, limit: Int, markersAfter: Long): List<SequencedRecord>

    /**
     * The stored copies in [group] ([RecordEnvelope.group]) with sequences past [after], in sequence order, at most
     * [limit].
     */
    fun group(accountId: Long, group: String, after: Long, limit: Int): List<SequencedRecord>

    /** The live copies of [kinds] with sequences past [after], in sequence order, at most [limit]. */
    fun liveOfKinds(accountId: Long, kinds: Collection<String>, after: Long, limit: Int): List<SequencedRecord>

    /**
     * The live copies of a [kind] the server reads itself, in sequence order. Only those are found without going
     * through all of the account's records (`records_read_index`).
     */
    fun live(accountId: Long, kind: String): List<StoredPayload>

    /** The live copies in [group] ([RecordEnvelope.group]), in sequence order. */
    fun liveInGroup(accountId: Long, group: String): List<StoredPayload>

    /** The groups the live copies of [kind] are in, one of those [live] finds. */
    fun groupsOf(accountId: Long, kind: String): Set<String>

    fun liveTotals(accountId: Long): RecordTotals

    /** Drops the deletion markers up to [through] and returns the newest sequence dropped, or null if none was. */
    fun dropMarkersThrough(accountId: Long, through: Long): Long?

    fun forgetChangesThrough(accountId: Long, through: Long)

    /**
     * Removes every record copy, applied change and history chain value of the account, and starts its history over
     * at [sequence], which must be past its current one, with [chain] as the chain there and nothing before it.
     */
    fun clear(accountId: Long, sequence: Long, chain: ByteArray)

    /**
     * Forgets the history chain before [before], except at the sequences of stored record copies, which a pull from
     * further back still pages through and hands out as positions.
     */
    fun forgetChainBefore(accountId: Long, before: Long)
}

class StoredPayload(val key: String, val kind: String, val kindVersion: Int, val payload: ByteArray)

data class RecordTotals(
    val records: Long,
    /** Of payloads, before compression. */
    val payloadBytes: Long,
)
