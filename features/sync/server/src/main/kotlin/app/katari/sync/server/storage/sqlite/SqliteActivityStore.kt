package app.katari.sync.server.storage.sqlite

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.server.activity.AccountActivity
import app.katari.sync.server.activity.AccountEvent
import app.katari.sync.server.activity.AccountEventKind
import app.katari.sync.server.activity.ActivityDevice
import app.katari.sync.server.activity.ActivityStore
import app.katari.sync.server.activity.DeviceHour
import app.katari.sync.server.activity.KindCount

internal class SqliteActivityStore(database: SyncServerDatabase) : ActivityStore {
    private val hours = database.account_activityQueries
    private val events = database.account_eventsQueries

    override fun add(accountId: Long, hour: Long, device: DeviceId, counts: Map<String, KindCount>) {
        counts.forEach { (kind, count) ->
            hours.add(
                accountId = accountId,
                hour = hour,
                deviceId = device.value,
                kind = kind,
                sent = count.sent,
                sentDeleted = count.sentDeleted,
                received = count.received,
                receivedDeleted = count.receivedDeleted,
            )
        }
    }

    override fun hoursSince(accountId: Long, fromHour: Long): List<DeviceHour> =
        hours.hoursSince(accountId, fromHour).executeAsList()
            // Ordered by hour, then device, so each device's hour is one run of rows
            .groupBy { it.hour to it.device_id }
            .map { (_, rows) ->
                val first = rows.first()
                DeviceHour(
                    hour = first.hour,
                    device = activityDevice(first.device_id, first.device_name, first.is_revoked),
                    kinds = rows.associate {
                        it.kind to KindCount(it.sent, it.sent_deleted, it.received, it.received_deleted)
                    },
                )
            }

    override fun insertEvent(
        accountId: Long,
        atMillis: Long,
        kind: AccountEventKind,
        device: DeviceId?,
        byUsername: String?,
        byDevice: DeviceId?,
    ) {
        events.insert(accountId, atMillis, kind, device?.value, byUsername, byDevice?.value)
    }

    override fun eventsSince(accountId: Long, fromMillis: Long): List<AccountEvent> =
        events.eventsSince(accountId, fromMillis).executeAsList().map {
            val device = it.device_id?.let { id -> activityDevice(id, it.device_name, it.is_revoked) }
            when (it.event) {
                AccountEventKind.LINKED -> AccountEvent.Linked(it.at, checkNotNull(device))
                AccountEventKind.REMOVED -> AccountEvent.Removed(
                    atMillis = it.at,
                    device = checkNotNull(device),
                    byUsername = it.by_username,
                    byDevice = it.by_device_id?.let { id -> activityDevice(id, it.by_device_name, it.by_is_revoked) },
                )
                AccountEventKind.SYNCED_DATA_DELETED ->
                    AccountEvent.SyncedDataDeleted(it.at, checkNotNull(it.by_username))
            }
        }

    override fun deleteBefore(hour: Long) {
        hours.deleteHoursBefore(hour)
        events.deleteEventsBefore(AccountActivity.startOf(hour))
    }

    // A device's row stays when it's removed and goes only with its account, which takes these rows with it.
    private fun activityDevice(id: Long, name: String?, isRevoked: Boolean?) =
        ActivityDevice(DeviceId(id), checkNotNull(name), isRevoked == true)
}
