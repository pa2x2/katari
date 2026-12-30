package app.katari.sync.client.connection

import app.katari.sync.data.Sync_state
import app.katari.sync.protocol.device.DeviceId
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** This device's connection to its sync server, as `sync_state` keeps it. */
data class SyncConnectionState(
    /**
     * Whether changes are captured, which they are while the device syncs: from choosing to sync after signing in
     * until it leaves its account or stops syncing to only keep backups there.
     */
    val enabled: Boolean,
    val device: DeviceId?,
    val server: HttpUrl?,
    val accountName: String?,
    /** The instance the position belongs to ([app.katari.sync.protocol.server.ServerIdentity.instanceId]). */
    val instanceId: String?,
    val position: Long,
    val chain: String,
    val stage: SyncStage,
    /** The server sequence a download or resync runs to, as the server last reported it; 0 when none runs. */
    val stageTarget: Long,
    /**
     * For a first download that started over, the full resync ([SyncStage.RESYNC] or
     * [SyncStage.RESYNC_WITHOUT_DELETIONS]) whose way it settles the records it took before and doesn't get back; null
     * otherwise.
     */
    val downloadRestartedAs: SyncStage?,
    val stopped: SyncStop?,
    /** Epoch milliseconds. */
    val lastSyncedAt: Long?,
    /** Epoch milliseconds of the first failure to reach the server since it was last reached. */
    val unreachableSince: Long?,
    /** The last message from another device handled here; only messages numbered past it are new. */
    val messagesHandled: Long,
    /**
     * The registration this device left its account by while its server couldn't hear of it, which it tells once
     * the server can be reached ([app.katari.sync.client.account.Disconnection.tellServer]); null when none waits.
     */
    val leftDevice: DeviceId?,
    val leftServer: HttpUrl?,
    /** The machine [device] was registered on ([app.katari.core.common.platform.ThisDevice.machineId]), if known. */
    val machine: String?,
) {
    /** Whether the device belongs to an account, signed in and registered, whether or not it syncs. */
    val isLinked: Boolean get() = device != null && server != null

    /** Whether the device syncs with its account, paused or not, rather than only keeping backups there. */
    val syncs: Boolean get() = enabled && isLinked

    internal companion object {
        fun of(row: Sync_state) = SyncConnectionState(
            enabled = row.enabled,
            device = row.device_id?.let(::DeviceId),
            server = row.server_url?.toHttpUrlOrNull(),
            accountName = row.account_name,
            instanceId = row.server_instance_id,
            position = row.cursor,
            chain = row.chain,
            stage = SyncStage.of(row.stage),
            stageTarget = row.stage_target,
            downloadRestartedAs = row.download_restarted_as?.let(SyncStage::of),
            stopped = SyncStop.of(row.stopped),
            lastSyncedAt = row.last_synced_at,
            unreachableSince = row.unreachable_since,
            messagesHandled = row.messages_handled,
            leftDevice = row.left_device_id?.let(::DeviceId),
            leftServer = row.left_server_url?.toHttpUrlOrNull(),
            machine = row.machine_id,
        )
    }
}
