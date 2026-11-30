package app.katari.sync.server.activity

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.record.RecordEnvelope
import app.katari.sync.server.device.Device
import app.katari.sync.server.storage.ServerStorage
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/**
 * An account's activity: what each of its devices sent and received, counted per kind of record and per hour, and what
 * happened to its devices and data apart from syncing. Counts come from the envelopes alone, never from payloads. All
 * of it is kept for [KEPT_FOR]; deleting the synced data keeps it, deleting the account removes it.
 *
 * Received counts what pulls handed out, so a page a device pulls again after losing the answer counts twice.
 */
class AccountActivity(
    private val storage: ServerStorage,
    private val clock: Clock,
) {
    /** Counts [records] as accepted from [device]. Must run inside the push's transaction. */
    fun sent(device: Device, records: List<RecordEnvelope>) =
        add(device, records) { KindCount(sent = 1, sentDeleted = if (it.deleted) 1 else 0) }

    /** Counts [records] as handed to [device] by a pull. */
    fun received(device: Device, records: List<RecordEnvelope>) {
        if (records.isEmpty()) return
        storage.transaction {
            add(device, records) { KindCount(received = 1, receivedDeleted = if (it.deleted) 1 else 0) }
        }
    }

    /** Must run inside the transaction that linked [device]. */
    fun linked(accountId: Long, device: DeviceId) =
        event(accountId, AccountEventKind.LINKED, device, byUsername = null, byDevice = null)

    /** Must run inside the transaction that removed [device]. */
    fun removed(accountId: Long, device: DeviceId, by: DeviceRemover) = when (by) {
        is DeviceRemover.OnWeb -> event(accountId, AccountEventKind.REMOVED, device, by.username, byDevice = null)
        is DeviceRemover.ByDevice -> event(accountId, AccountEventKind.REMOVED, device, byUsername = null, by.device)
    }

    /** Must run inside the transaction that deleted the data. */
    fun syncedDataDeleted(accountId: Long, byUsername: String) =
        event(accountId, AccountEventKind.SYNCED_DATA_DELETED, device = null, byUsername, byDevice = null)

    /** Everything kept for the account, newest first. */
    fun of(accountId: Long): Activity {
        val from = clock.now() - KEPT_FOR
        return storage.read {
            Activity(
                hours = storage.activity.hoursSince(accountId, hourOf(from.toEpochMilliseconds())),
                events = storage.activity.eventsSince(accountId, from.toEpochMilliseconds()),
            )
        }
    }

    fun forgetOld() = storage.transaction {
        storage.activity.deleteBefore(hourOf((clock.now() - KEPT_FOR).toEpochMilliseconds()))
    }

    private inline fun add(device: Device, records: List<RecordEnvelope>, count: (RecordEnvelope) -> KindCount) {
        if (records.isEmpty()) return
        val counts = records.groupingBy { it.kind }.fold(KindCount()) { total, record -> total + count(record) }
        storage.activity.add(device.accountId, hourOf(clock.now().toEpochMilliseconds()), device.id, counts)
    }

    private fun event(
        accountId: Long,
        kind: AccountEventKind,
        device: DeviceId?,
        byUsername: String?,
        byDevice: DeviceId?,
    ) = storage.activity.insertEvent(
        accountId,
        clock.now().toEpochMilliseconds(),
        kind,
        device,
        byUsername,
        byDevice,
    )

    companion object {
        val KEPT_FOR = 30.days

        fun hourOf(millis: Long): Long = millis / 1.hours.inWholeMilliseconds

        fun startOf(hour: Long): Long = hour * 1.hours.inWholeMilliseconds
    }
}

/** An account's kept activity, newest first. */
data class Activity(val hours: List<DeviceHour>, val events: List<AccountEvent>)
