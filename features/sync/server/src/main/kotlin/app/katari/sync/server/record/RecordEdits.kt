package app.katari.sync.server.record

import app.katari.sync.protocol.clock.HybridLogicalClock
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.protocol.record.RecordEnvelope
import app.katari.sync.records.RecordFormat
import app.katari.sync.records.payload.Tombstone
import app.katari.sync.records.payload.newestEdit
import app.katari.sync.server.live.AccountChanges
import app.katari.sync.server.storage.ServerStorage
import kotlinx.serialization.protobuf.ProtoBuf
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID
import kotlin.time.Clock

/**
 * Changes records of an account as its person does on the web page, of the few kinds the server reads. Each change is
 * made on the copy the account holds as it is written, so none is ever stale, and is stamped after every edit in that
 * copy, so it wins over what devices did before it as if a device had made it.
 *
 * A record in a version only newer apps write is left as it is: written over, it would lose what they put there.
 */
class RecordEdits(
    private val storage: ServerStorage,
    private val changes: AccountChanges,
    private val clock: Clock,
) {
    /** Stamps name the device that made the edit, and the page is none: the server stands in with an id of its own. */
    private val page: DeviceId by lazy {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest("katari-web-page\u0000${storage.instanceId}".encodeToByteArray())
        DeviceId(ByteBuffer.wrap(hash).getLong())
    }

    /** Whether the copy [record] was made on the page rather than sent by a device. */
    fun isMadeOnPage(record: RecordEnvelope): Boolean = record.device == page

    /** Makes every change of [block] together, and tells the account's devices. */
    fun edit(accountId: Long, block: Editing.() -> Unit) {
        val sequence = storage.transaction {
            val editing = Editing(accountId)
            editing.block()
            editing.finish()
        } ?: return
        changes.announce(accountId, sequence)
    }

    inner class Editing internal constructor(private val accountId: Long) {
        private val history = HistoryWriter(storage, accountId)

        /** Deletes the record [key], which its marker keeps as [last] makes it; one that is gone already stays so. */
        fun <P : Any> delete(format: RecordFormat<P>, key: String, last: (P) -> P = { it }) {
            val stored = storage.records.copiesOf(accountId, listOf(key)).firstOrNull() ?: return
            val record = stored.record
            if (record.deleted || !format.reads(record.kindVersion)) return
            val payload = format.decode(record.payload)
            val at = HybridLogicalClock(page, clock, start = newestEdit(format.serializer, payload)).now()
            val marker = Tombstone(deletedAt = at, last = format.encode(last(payload), previous = record.payload))
            val _ = history.write(
                RecordEnvelope(
                    key = key,
                    kind = format.name,
                    kindVersion = format.version,
                    basedOn = stored.sequence,
                    changeId = UUID.randomUUID().toString(),
                    device = page,
                    deleted = true,
                    payload = ProtoBuf.encodeToByteArray(Tombstone.serializer(), marker),
                    group = record.group,
                ),
                replacing = true,
            )
        }

        /**
         * Writes the record [key] as [make] has it, given its payload before, null where the account has none, and the
         * time to stamp what it changes. Nothing is written when it changes nothing. [files] are those the payload
         * refers to.
         */
        fun <P : Any> put(
            format: RecordFormat<P>,
            key: String,
            files: (P) -> List<FileReference>,
            make: (before: P?, now: HybridTimestamp) -> P,
        ) {
            val stored = storage.records.copiesOf(accountId, listOf(key)).firstOrNull()
            val live = stored?.record?.takeUnless { it.deleted }
            if (live != null && !format.reads(live.kindVersion)) return
            val before = live?.let { format.decode(it.payload) }
            val lastEdit = when {
                before != null -> newestEdit(format.serializer, before)
                stored != null -> newestEdit(
                    Tombstone.serializer(),
                    ProtoBuf.decodeFromByteArray(Tombstone.serializer(), stored.record.payload),
                )
                else -> null
            }
            val payload = make(before, HybridLogicalClock(page, clock, start = lastEdit).now())
            if (payload == before) return
            val _ = history.write(
                RecordEnvelope(
                    key = key,
                    kind = format.name,
                    kindVersion = format.version,
                    basedOn = stored?.sequence ?: 0,
                    changeId = UUID.randomUUID().toString(),
                    device = page,
                    payload = format.encode(payload, previous = live?.payload),
                    files = files(payload),
                    group = live?.group ?: format.groupOf(payload).orEmpty(),
                ),
                replacing = stored != null,
            )
        }

        /** The account's sequence now, null when nothing was changed. */
        internal fun finish(): Long? {
            history.finish()
            return history.sequence.takeIf { history.wrote }
        }
    }
}
