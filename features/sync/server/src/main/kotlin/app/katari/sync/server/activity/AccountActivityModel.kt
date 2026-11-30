package app.katari.sync.server.activity

import app.katari.sync.protocol.device.DeviceId

/** One kind of record a device sent and received in an hour. Deletions are counted in [sent] and [received] too. */
data class KindCount(
    val sent: Long = 0,
    val sentDeleted: Long = 0,
    val received: Long = 0,
    val receivedDeleted: Long = 0,
) {
    operator fun plus(other: KindCount) = KindCount(
        sent = sent + other.sent,
        sentDeleted = sentDeleted + other.sentDeleted,
        received = received + other.received,
        receivedDeleted = receivedDeleted + other.receivedDeleted,
    )
}

/** A device as the Activity page names it; a removed one keeps its name. */
data class ActivityDevice(val id: DeviceId, val name: String, val isRemoved: Boolean)

/** What [device] sent and received in the hour starting at [hour] (whole hours since the epoch), by kind. */
data class DeviceHour(val hour: Long, val device: ActivityDevice, val kinds: Map<String, KindCount>)

/** What happened to an account's devices or data apart from syncing. */
sealed interface AccountEvent {
    val atMillis: Long

    data class Linked(override val atMillis: Long, val device: ActivityDevice) : AccountEvent

    /** Removed by [byUsername] on the web page, or by [byDevice], which is [device] itself when it disconnected. */
    data class Removed(
        override val atMillis: Long,
        val device: ActivityDevice,
        val byUsername: String?,
        val byDevice: ActivityDevice?,
    ) : AccountEvent

    data class SyncedDataDeleted(override val atMillis: Long, val byUsername: String) : AccountEvent
}

/** How an event is stored; the names are kept in the database, so they never change. */
enum class AccountEventKind {
    LINKED,
    REMOVED,
    SYNCED_DATA_DELETED,
}

/** Who removed a device: someone on the web page, or a device of the account, the removed one itself included. */
sealed interface DeviceRemover {
    data class OnWeb(val username: String) : DeviceRemover

    data class ByDevice(val device: DeviceId) : DeviceRemover
}
