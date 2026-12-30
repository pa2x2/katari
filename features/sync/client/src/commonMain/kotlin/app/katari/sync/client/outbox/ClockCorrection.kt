package app.katari.sync.client.outbox

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.kind.SyncKinds
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.client.record.newChangeId
import app.katari.sync.protocol.clock.HybridLogicalClock
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.records.payload.Tombstone
import app.katari.sync.records.payload.editsOf
import app.katari.sync.records.payload.redatedEdits
import dev.zacsweers.metro.Inject
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import java.util.TreeSet
import kotlin.time.Clock

/**
 * Puts right what this device's clock left behind while it ran ahead, once it tells the right time again. Edits made
 * meanwhile are dated ahead, and so is every edit after them, as an edit is never dated before an earlier one
 * ([EditStamper]). Other devices set all of them aside until that time comes
 * ([app.katari.sync.client.apply.HoldReason.AHEAD]), which can be years.
 *
 * Which of the two times was wrong is told by the server's: only when it agrees with this device's clock are the edits
 * ahead of it dated now, in the order they were made.
 */
@Inject
class ClockCorrection(
    private val handler: DatabaseHandler,
    private val writing: SyncWriting,
) {
    /** Whether this device dates its edits further ahead of its clock than other devices take. */
    suspend fun isNeeded(): Boolean {
        val clock = handler.await { sync_clockQueries.get().awaitAsOne() }
        return maxOf(clock.issued_physical, clock.seen_physical) - now() > MAX_AHEAD
    }

    /** Dates the edits ahead now, unless [serverTime] (epoch milliseconds, null when not told) differs from the clock. */
    suspend fun correct(serverTime: Long?) {
        if (serverTime == null || serverTime - now() !in -MAX_AHEAD..MAX_AHEAD) return
        writing.write {
            val now = now()
            val ahead = TreeSet<HybridTimestamp>()
            val records = recordsAhead(now, ahead)
            val redated = ahead.withIndex().associate { (index, edit) -> edit to edit.copy(now, index) }
            records.forEach { redate(it) { edit -> redated[edit] ?: edit } }
            val clock = sync_clockQueries.get().awaitAsOne()
            val next = ahead.size.toLong()
            if (clock.issued_physical > now) sync_clockQueries.setIssued(now, next)
            if (clock.seen_physical > now) sync_clockQueries.setSeen(now, next)
            logcat(LogPriority.INFO) { "The clock ran ahead before: ${records.size} sync records dated now" }
        }
    }

    /** The records holding edits dated after [now], each of which is added to [ahead]. */
    private suspend fun Database.recordsAhead(
        now: Long,
        ahead: MutableSet<HybridTimestamp>,
    ): List<Pair<String, String>> =
        buildList {
            SyncKinds.all.forEach { kind ->
                var afterRow = 0L
                while (true) {
                    val page = sync_recordsQueries.kindPageAfter(kind.name, afterRow, PAGE).awaitAsList()
                    page.forEach { record ->
                        val edits = kind.edits(RecordState.of(record.deleted, record.payload))
                            .filter { it.physicalMillis > now }
                        if (edits.isNotEmpty()) add(kind.name to record.record_key)
                        ahead += edits
                    }
                    afterRow = page.lastOrNull()?.row ?: break
                }
            }
        }

    private suspend fun Database.redate(record: Pair<String, String>, date: (HybridTimestamp) -> HybridTimestamp) {
        val (kindName, key) = record
        val stored = sync_recordsQueries.getByKey(key).awaitAsOne()
        val state = checkNotNull(
            SyncKinds.named(kindName),
        ).redated(RecordState.of(stored.deleted, stored.payload), date)
        sync_recordsQueries.setPayload(payload = state.bytes, changeId = newChangeId(), recordKey = key)
    }

    private fun <P : Any> SyncedKind<P>.edits(state: RecordState): Set<HybridTimestamp> = when (state) {
        is RecordState.Live -> editsOf(serializer, decode(state.bytes))
        is RecordState.Deleted -> buildSet {
            add(state.tombstone.deletedAt)
            if (state.tombstone.last.isNotEmpty()) addAll(editsOf(serializer, decode(state.tombstone.last)))
        }
    }

    private fun <P : Any> SyncedKind<P>.redated(
        state: RecordState,
        date: (HybridTimestamp) -> HybridTimestamp,
    ): RecordState = when (state) {
        is RecordState.Live -> RecordState.Live(redated(state.bytes, date))
        is RecordState.Deleted -> {
            val tombstone = state.tombstone
            val last = if (tombstone.last.isEmpty()) tombstone.last else redated(tombstone.last, date)
            RecordState.Deleted(Tombstone(date(tombstone.deletedAt), tombstone.replacedBy, last))
        }
    }

    private fun <P : Any> SyncedKind<P>.redated(payload: ByteArray, date: (HybridTimestamp) -> HybridTimestamp) =
        encode(redatedEdits(serializer, decode(payload), date), previous = payload)

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()

    private companion object {
        val MAX_AHEAD = HybridLogicalClock.MAX_AHEAD.inWholeMilliseconds
        const val PAGE = 500L
    }
}
