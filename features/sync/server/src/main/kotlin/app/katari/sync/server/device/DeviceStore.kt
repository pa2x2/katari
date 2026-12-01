package app.katari.sync.server.device

import app.katari.sync.protocol.device.DeviceDescription
import app.katari.sync.protocol.device.DeviceId

interface DeviceStore {
    /** Revoked and retired devices count too, since their ids are never given out again. */
    fun exists(id: DeviceId): Boolean

    fun insert(
        id: DeviceId,
        accountId: Long,
        description: DeviceDescription,
        tokenHash: ByteArray,
        registeredAtMillis: Long,
    )

    fun byTokenHash(tokenHash: ByteArray): Device?

    fun byId(id: DeviceId): Device?

    /** The account's devices that are not revoked, oldest first. */
    fun activeIn(accountId: Long): List<Device>

    fun describe(id: DeviceId, description: DeviceDescription)

    /** Moves the device's last-seen time forward to [seenAtMillis]; it never moves back. */
    fun touch(id: DeviceId, seenAtMillis: Long)

    /** Notes that the server refused the device's app, which speaks sync [protocol], at [atMillis]. */
    fun noteVersionRefused(id: DeviceId, protocol: Int, atMillis: Long)

    /** Devices refused for their protocol at [sinceMillis] or later and not let in since, most recent first. */
    fun versionRefusedSince(sinceMillis: Long): List<VersionRefusedDevice>

    fun setSyncedUpTo(id: DeviceId, position: Long)

    fun setDownloadStart(id: DeviceId, position: Long)

    /** Whether the device keeps backups without syncing; one that does no longer holds back deletion markers. */
    fun setBackupsOnly(id: DeviceId, backupsOnly: Boolean)

    fun revoke(id: DeviceId)

    fun revokeAll(accountId: Long)

    /** Keeps the account's device ids and tokens past the account's deletion, which removes their rows. */
    fun retireAll(accountId: Long)

    /** Whether the token was a device's in an account since deleted. */
    fun isRetiredToken(tokenHash: ByteArray): Boolean

    /**
     * The lowest position among the account's devices that still hold back deletion markers: not revoked, pulled at
     * least once, and seen at [seenSinceMillis] or later. Null when no device does.
     */
    fun oldestHeldPosition(accountId: Long, seenSinceMillis: Long): Long?
}
