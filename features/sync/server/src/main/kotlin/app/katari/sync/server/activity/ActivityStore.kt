package app.katari.sync.server.activity

import app.katari.sync.protocol.device.DeviceId

interface ActivityStore {
    /** Adds [counts], by kind, to what [device] sent and received in [hour]; called inside a transaction. */
    fun add(accountId: Long, hour: Long, device: DeviceId, counts: Map<String, KindCount>)

    /** The account's counts from [fromHour] on, newest hour first. */
    fun hoursSince(accountId: Long, fromHour: Long): List<DeviceHour>

    /**
     * [device] is the device it happened to, null for [AccountEventKind.SYNCED_DATA_DELETED]; [byUsername] who did it
     * on the web page, or [byDevice] the device that did.
     */
    fun insertEvent(
        accountId: Long,
        atMillis: Long,
        kind: AccountEventKind,
        device: DeviceId?,
        byUsername: String?,
        byDevice: DeviceId?,
    )

    /** The account's events from [fromMillis] on, newest first. */
    fun eventsSince(accountId: Long, fromMillis: Long): List<AccountEvent>

    /** Drops every account's counts before [hour] and events before its start. */
    fun deleteBefore(hour: Long)
}
