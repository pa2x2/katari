package app.katari.sync.client.connection

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.katari.core.common.platform.ThisDevice
import app.katari.sync.protocol.device.RegisterDeviceResponse
import app.katari.sync.protocol.server.ServerIdentity
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okhttp3.HttpUrl
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import kotlin.time.Clock

/**
 * This device's connection to its account: the state in `sync_state`, which no backup holds, and the token in the
 * platform's secret store. The token is remembered once read, since every call to the server needs it; a store that
 * can't be read now is asked again next time.
 */
@Inject
@SingleIn(AppScope::class)
class SyncConnection(
    private val handler: DatabaseHandler,
    private val tokens: DeviceTokenStore,
    private val thisDevice: ThisDevice,
) {
    @Volatile
    private var token: Remembered? = null

    // One read at a time, so a locked keyring never asks the person twice at once
    private val reading = Mutex()

    suspend fun state(): SyncConnectionState = handler.await {
        SyncConnectionState.of(sync_stateQueries.get().awaitAsOne())
    }

    fun states(): Flow<SyncConnectionState> = handler.subscribeToOne { sync_stateQueries.get() }
        .map(SyncConnectionState::of)
        .distinctUntilChanged()

    /** Null when no token is saved. Throws [java.io.IOException] when the store can't be read now. */
    suspend fun token(): String? {
        token?.let { return it.value }
        return reading.withLock {
            token?.let { return it.value }
            withContext(Dispatchers.IO) { tokens.read() }.also { token = Remembered(it) }
        }
    }

    /** Lets the next read of the token ask the person to unlock the store, for a sync they started. */
    fun allowAskingForToken() {
        tokens.allowAsking()
    }

    /**
     * Keeps what registering with [server] gave the device, starting the connection at [stage]. The token is saved
     * first: a connection the device can't sign its calls for is no connection.
     */
    suspend fun connect(server: HttpUrl, registered: RegisterDeviceResponse, stage: SyncStage) {
        withContext(Dispatchers.IO) { tokens.write(registered.token) }
        token = Remembered(registered.token)
        handler.await {
            sync_stateQueries.connect(
                serverUrl = server.toString(),
                deviceId = registered.device.value,
                accountName = registered.accountName,
                serverInstanceId = registered.server.instanceId,
                machineId = thisDevice.machineId,
                stage = stage.stored,
            )
        }
    }

    /** Keeps [server] as where this device's server is now, the same one at another address. */
    suspend fun moveTo(server: HttpUrl) {
        handler.await(inTransaction = true) {
            val device = sync_stateQueries.get().awaitAsOne().device_id
            sync_stateQueries.setServer(serverUrl = server.toString(), deviceId = device)
        }
    }

    suspend fun setStage(stage: SyncStage, target: Long = 0) {
        handler.await { sync_stateQueries.setStage(stage.stored, target) }
    }

    /**
     * Moves the device's position to [server]'s after a push the server says was all it took since, so the device
     * doesn't pull its own records back (D064).
     */
    suspend fun passOwnPush(server: ServerIdentity) {
        handler.await {
            sync_stateQueries.passOwnPush(
                cursor = server.sequence,
                chain = server.chain,
                serverInstanceId = server.instanceId,
            )
        }
    }

    /** Starts a full resync at [stage] from [server]'s first record. */
    suspend fun restart(stage: SyncStage, server: ServerIdentity) {
        handler.await { sync_stateQueries.restartPosition(stage.stored, server.sequence, server.instanceId) }
    }

    suspend fun stop(reason: SyncStop?) {
        handler.await { sync_stateQueries.setStopped(reason?.stored) }
    }

    /** The server answered; [synced] when a whole sync finished with it. */
    suspend fun reached(synced: Boolean) {
        val now = Clock.System.now().toEpochMilliseconds()
        handler.await { sync_stateQueries.reached(syncedAt = now.takeIf { synced }, machineId = thisDevice.machineId) }
    }

    suspend fun messagesHandled(through: Long) {
        handler.await { sync_stateQueries.setMessagesHandled(through) }
    }

    suspend fun unreachable() {
        handler.await { sync_stateQueries.unreachable(Clock.System.now().toEpochMilliseconds()) }
    }

    /**
     * Forgets the connection, leaving [reason] for the person to read; capture is stopped apart. The token goes too,
     * unless [tellServerLater]: then it stays for the registration the device leaves by, along with its DeviceId and
     * server ([SyncConnectionState.leftDevice]), until [forgetLeft].
     */
    suspend fun forget(reason: SyncStop?, tellServerLater: Boolean = false) {
        if (!tellServerLater) forgetToken()
        handler.await(inTransaction = true) {
            val left = sync_stateQueries.get().awaitAsOne().takeIf { tellServerLater }
            sync_stateQueries.forget(
                stopped = reason?.stored,
                leftDeviceId = left?.device_id,
                leftServerUrl = left?.server_url,
            )
            clearBookkeeping()
        }
    }

    /**
     * Keeps the device in its account without syncing, to keep backups there (D017): the sync bookkeeping goes as when
     * it leaves, so syncing again starts with a first sync, as for any device with data of its own; capture is stopped
     * apart.
     */
    suspend fun stopSyncing() {
        handler.await(inTransaction = true) {
            val state = sync_stateQueries.get().awaitAsOne()
            sync_stateQueries.connect(
                serverUrl = state.server_url,
                deviceId = state.device_id,
                accountName = state.account_name,
                serverInstanceId = state.server_instance_id,
                machineId = state.machine_id,
                stage = SyncStage.JOINING.stored,
            )
            clearBookkeeping()
        }
    }

    private suspend fun Database.clearBookkeeping() {
        sync_recordsQueries.clear()
        sync_pendingQueries.clear()
        sync_outboxQueries.clear()
        sync_message_outboxQueries.clear()
        sync_filesQueries.clear()
        sync_filesQueries.clearUploads()
        sync_arrived_settingsQueries.clear()
        sync_local_sourceQueries.clearTitles()
        sync_local_sourceQueries.clearFiles()
        sync_local_sourceQueries.clearCopies()
        sync_local_sourceQueries.clearHoldings()
        sync_local_sourceQueries.clearNews()
        sync_local_sourceQueries.clearTouched()
        sync_local_sourceQueries.checkAllAgain()
    }

    /** Forgets the registration the device left by, and its token, once the server heard of it or never can. */
    suspend fun forgetLeft() {
        forgetToken()
        handler.await { sync_stateQueries.forgetLeft() }
    }

    /** Forgets the token alone, keeping the device's records for when it signs in again. */
    suspend fun forgetToken() {
        token = Remembered(null)
        try {
            withContext(Dispatchers.IO) { tokens.write(null) }
        } catch (e: Exception) {
            // The server no longer takes it either way; a keyring that can't be reached keeps a dead token.
            logcat(LogPriority.WARN, e) { "Can't forget the sync device token" }
        }
    }

    suspend fun dismissNotice() {
        handler.await { sync_stateQueries.dismiss() }
    }

    private class Remembered(val value: String?)
}
