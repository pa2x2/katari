package app.katari.sync.client.account

import app.katari.sync.client.capture.SyncCapture
import app.katari.sync.client.connection.DeviceNaming
import app.katari.sync.client.connection.DeviceTokenStore
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.connection.SyncConnectionState
import app.katari.sync.client.connection.SyncStage
import app.katari.sync.client.connection.SyncStop
import app.katari.sync.client.firstsync.FirstSyncSteps
import app.katari.sync.client.firstsync.ProfileChoice
import app.katari.sync.client.firstsync.ProfilePairing
import app.katari.sync.client.resync.FullResync
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.client.server.ServerAddress
import app.katari.sync.client.server.SyncFailure
import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.client.server.SyncServerClients
import app.katari.sync.client.server.compatibility
import app.katari.sync.protocol.device.DeviceDescription
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.device.OneTimeCodeKind
import app.katari.sync.protocol.device.RegisterDeviceResponse
import app.katari.sync.protocol.link.LinkCodeLink
import app.katari.sync.protocol.version.ProtocolCompatibility
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import logcat.LogPriority
import okhttp3.HttpUrl
import tachiyomi.core.common.util.system.logcat
import java.io.IOException

/**
 * What the Sync screens ask of sync (D027, D030, D050): checking a server, joining an account by password, link
 * code or invite, the account's devices and link codes, the first-sync choices, and leaving.
 *
 * A device that joins asks the person whether it syncs or only keeps backups in the account (D017). One that syncs
 * starts capture at once and leaves the first sync to a background run, so the app is usable meanwhile. A device
 * that had to sign in again to the same server ([SyncStop.SIGN_IN_AGAIN]) keeps what it captured and resyncs
 * in full instead (D048): it asks nothing, since its records already merged with the account's before. Its earlier
 * registration in the account is removed, so the server doesn't keep holding history back for it.
 */
@Inject
class SyncAccount(
    private val clients: SyncServerClients,
    private val connection: SyncConnection,
    private val tokens: DeviceTokenStore,
    private val naming: DeviceNaming,
    private val capture: SyncCapture,
    private val runs: SyncRuns,
    private val resync: FullResync,
    private val firstSync: FirstSyncSteps,
    private val devices: DeviceDirectory,
    private val disconnection: Disconnection,
    private val deviceChanges: DeviceListChanges,
) {
    /** Changes whenever the server says a device joined, left or described itself anew, while the app listens live. */
    val deviceListChanges: Flow<Long> get() = deviceChanges.heard

    /**
     * What [address] leads to. A local-network address typed without a scheme that finds no sync server over HTTPS is
     * tried over plain HTTP; when nothing answers there, the HTTPS answer says why.
     */
    suspend fun checkServer(address: String): ServerCheck {
        val parsed = when (val parsed = ServerAddress.parse(address)) {
            is ServerAddress.Accepted -> parsed
            ServerAddress.Malformed -> return ServerCheck.Malformed
            ServerAddress.PlainHttpOutsideLocalNetwork -> return ServerCheck.PlainHttpOutsideLocalNetwork
        }
        val checked = checkServer(parsed.url)
        val fallback = parsed.plainHttpFallback
        if (fallback == null || (checked != ServerCheck.Unreachable && checked != ServerCheck.NotASyncServer)) {
            return checked
        }
        return checkServer(fallback).takeIf { it != ServerCheck.Unreachable } ?: checked
    }

    private suspend fun checkServer(url: HttpUrl): ServerCheck {
        val info = try {
            clients.of(url).info()
        } catch (_: SyncFailure.Unreachable) {
            return ServerCheck.Unreachable
        } catch (_: SyncFailure) {
            return ServerCheck.NotASyncServer
        }
        val compatibility = info.protocolVersions.compatibility()
        return when {
            compatibility != ProtocolCompatibility.SUPPORTED -> ServerCheck.Incompatible(compatibility)
            info.needsSetup -> ServerCheck.NeedsSetup(url)
            else -> ServerCheck.Ready(url, isPlainHttp = !url.isHttps, instanceId = info.instanceId)
        }
    }

    suspend fun signIn(address: String, username: String, password: String): JoinResult =
        join(address) { client, device -> client.signIn(device, username.trim(), password) }

    /**
     * What a typed or scanned code is, for asking before joining with a link code or creating an account with an invite
     * (D027); the code stays usable. Fails as using the code would.
     */
    suspend fun lookUpCode(address: String, code: String): CodeLookup {
        val check = checkServer(address)
        if (check !is ServerCheck.Ready) return CodeLookup.Failed(JoinResult.ServerNotReady(check))
        val found = try {
            clients.of(check.server).lookUpCode(code.trim())
        } catch (e: SyncFailure.Refused) {
            return CodeLookup.Failed(JoinResult.Refused(e.reason))
        } catch (_: SyncFailure.Unreachable) {
            return CodeLookup.Failed(JoinResult.Unreachable)
        } catch (_: SyncFailure.NotASyncServer) {
            return CodeLookup.Failed(JoinResult.ServerNotReady(ServerCheck.NotASyncServer))
        }
        return when (found.kind) {
            OneTimeCodeKind.INVITE -> CodeLookup.Invite
            OneTimeCodeKind.RESET_CODE ->
                found.accountName
                    ?.let(CodeLookup::ResetCode)
                    ?: CodeLookup.Failed(JoinResult.ServerNotReady(ServerCheck.NotASyncServer))
            OneTimeCodeKind.LINK_CODE ->
                found.accountName
                    ?.let { CodeLookup.LinkCode(it, found.fromDevice, found.fromWebPage) }
                    ?: CodeLookup.Failed(JoinResult.ServerNotReady(ServerCheck.NotASyncServer))
        }
    }

    suspend fun redeemLinkCode(address: String, code: String): JoinResult =
        join(address) { client, device -> client.redeemLinkCode(device, code.trim()) }

    suspend fun redeemInvite(address: String, code: String, username: String, password: String): JoinResult =
        join(address) { client, device -> client.redeemInvite(device, code.trim(), username.trim(), password) }

    /** Sets a new password with an admin's reset code (D009), signing this device in to that account with it. */
    suspend fun redeemResetCode(address: String, code: String, password: String): JoinResult =
        join(address) { client, device -> client.redeemResetCode(device, code.trim(), password) }

    private suspend fun join(
        address: String,
        register: suspend (SyncServerClient, DeviceDescription) -> RegisterDeviceResponse,
    ): JoinResult {
        if (!tokens.isAvailable) return JoinResult.NoSecretStore
        val check = checkServer(address)
        if (check !is ServerCheck.Ready) return JoinResult.ServerNotReady(check)
        val registered = try {
            register(clients.of(check.server), naming.description())
        } catch (e: SyncFailure.Refused) {
            return JoinResult.Refused(e.reason)
        } catch (_: SyncFailure.Unreachable) {
            return JoinResult.Unreachable
        } catch (_: SyncFailure.NotASyncServer) {
            return JoinResult.ServerNotReady(ServerCheck.NotASyncServer)
        }
        val next = runs.exclusive {
            // Registering anew replaces the token a registration left earlier still needs, so the server is told now
            disconnection.tellServer()
            val previous = connection.state()
            val syncs = start(check.server, registered, previous)
            val client = clients.of(check.server, registered.token)
            retire(client, previous, registered)
            setNameApart(client, registered.device)
            when {
                !syncs -> AfterJoin.ASKS_USE
                compareWithAccount(client) -> AfterJoin.FIRST_SYNC_CHOICES
                else -> AfterJoin.SYNCING
            }
        }
        if (next != AfterJoin.ASKS_USE) runs.request()
        return JoinResult.Joined(next)
    }

    /**
     * The device syncs with its account from now, starting with its first sync (D017); [AccountCall.Done] says whether
     * the first-sync choices wait for the person.
     */
    suspend fun startSyncing(): AccountCall<Boolean> {
        val started = runs.exclusive {
            linked { client, _ ->
                client.setSyncing(true)
                if (!connection.state().enabled) capture.start()
                compareWithAccount(client)
            }
        }
        if (started is AccountCall.Done) runs.request()
        return started
    }

    /**
     * The device stops syncing and only keeps backups in its account (D017). The server hears of it first, so it no
     * longer keeps the history this device would need; syncing again starts with a first sync.
     */
    suspend fun stopSyncing(): AccountCall<Unit> = runs.interrupting {
        linked { client, _ ->
            client.setSyncing(false)
            disconnection.stopSyncing()
        }
    }

    /**
     * Numbers this device's name when another device of the account has it, before the first pull tells the
     * account. A server that can't be reached for the list leaves the name as it is.
     */
    private suspend fun setNameApart(client: SyncServerClient, device: DeviceId) {
        val listed = try {
            client.devices().devices
        } catch (_: SyncFailure) {
            return
        }
        devices.remember(listed)
        naming.setApart(listed.filter { it.id != device }.map { it.description.name })
    }

    /**
     * Takes the first step of the first sync now rather than in the run, so whoever signed in learns at once whether
     * the choices wait for them. A server that can't be reached for it leaves the step to the run.
     */
    private suspend fun compareWithAccount(client: SyncServerClient): Boolean {
        if (connection.state().stage != SyncStage.JOINING) return false
        try {
            firstSync.join(client)
        } catch (_: SyncFailure) {
            return false
        }
        return connection.state().stage == SyncStage.CHOOSING
    }

    /**
     * Keeps the connection [registered] gave; returns whether the device syncs on with it, or waits to be told whether
     * it syncs at all (D017).
     */
    private suspend fun start(
        server: HttpUrl,
        registered: RegisterDeviceResponse,
        previous: SyncConnectionState,
    ): Boolean {
        // Signing in again to the account and server storage the device synced with resumes it in full, or goes on
        // with its first sync. Another account, or a server that lost its storage and started over, is one the device
        // never synced with: it joins as a device with data of its own, so its profiles pair with the account's by
        // name (D065).
        val returning = previous.syncs && previous.stopped == SyncStop.SIGN_IN_AGAIN && previous.server == server &&
            previous.instanceId == registered.server.instanceId && previous.accountName == registered.accountName
        if (returning) {
            // Going straight to a resync would skip what is left of a first sync, such as recording the device's rows
            when (val stage = previous.stage) {
                SyncStage.JOINING, SyncStage.CHOOSING -> connection.connect(server, registered, SyncStage.JOINING)
                SyncStage.RECORDING, SyncStage.RECORDING_KEPT -> {
                    connection.connect(server, registered, stage)
                    connection.setStage(stage, target = registered.server.sequence)
                }
                SyncStage.DOWNLOADING, SyncStage.SETTINGS -> {
                    connection.connect(server, registered, SyncStage.DOWNLOADING)
                    resync.restartDownload(SyncStage.RESYNC, registered.server)
                }
                SyncStage.RESYNC, SyncStage.RESYNC_WITHOUT_DELETIONS, SyncStage.READY -> {
                    connection.connect(server, registered, SyncStage.RESYNC)
                    resync.start(SyncStage.RESYNC, registered.server)
                }
            }
            return true
        }
        // The same account keeps what this device synced with it, and capture goes on with the edits made meanwhile
        // (D066). Whatever a connection to another account left meant something only there.
        val sameAccount = previous.isLinked && previous.accountName == registered.accountName
        if (previous.isLinked && !sameAccount) disconnection.leave(reason = null)
        connection.connect(server, registered, SyncStage.JOINING)
        return sameAccount && previous.syncs
    }

    /**
     * Removes the registration this device had in the account before signing in again, on the same server storage. Left
     * there, it would count as a device that stopped syncing midway, whose position holds back the server's clean-up
     * of deletions and history until it has been silent for months. A server that can't be reached for it leaves it in
     * the device list, to remove there. So does another machine, which this app's data was copied from: the registration
     * is that one's, which may still sync with it.
     */
    private suspend fun retire(
        client: SyncServerClient,
        previous: SyncConnectionState,
        registered: RegisterDeviceResponse,
    ) {
        val old = previous.device ?: return
        val sameAccount = previous.instanceId == registered.server.instanceId &&
            previous.accountName == registered.accountName
        if (old == registered.device || !sameAccount || previous.machine != connection.state().machine) return
        try {
            val _ = client.revoke(old)
        } catch (e: SyncFailure) {
            logcat(LogPriority.INFO, e) { "Couldn't remove this device's earlier registration" }
        }
    }

    /** This device's ID in its account, known without the server; null while the device has never joined one. */
    suspend fun thisDevice(): DeviceId? = connection.state().device

    /** The account's devices as last listed ([DeviceDirectory]), which [devices] lists again. */
    fun listedDevices(): Flow<List<AccountDevice>> = combine(
        devices.devices(),
        connection.states().map { it.device }.distinctUntilChanged(),
    ) { listed, thisDevice -> listed.map { AccountDevice(it, isThisDevice = it.id == thisDevice) } }

    /** Names this device [name], in its own listing at once and in the account with the sync this starts. */
    suspend fun renameThisDevice(name: String) {
        naming.rename(name)
        thisDevice()?.let { devices.rename(it, naming.name()) }
        syncNow()
    }

    suspend fun devices(): AccountCall<List<AccountDevice>> = linked { client, device ->
        client.devices().devices.also { devices.remember(it) }.map { AccountDevice(it, isThisDevice = it.id == device) }
    }

    suspend fun createLinkCode(): AccountCall<LinkCodeOffer> = linked { client, _ ->
        val code = client.createLinkCode()
        val link = LinkCodeLink(client.server.toString(), code.code, connection.state().accountName, naming.name())
        LinkCodeOffer(code.code, code.expiresAtMillis, link)
    }

    /** Removes another device of the account; this device leaves with [disconnect]. */
    suspend fun removeDevice(id: DeviceId): AccountCall<Boolean> = linked { client, device ->
        require(id != device) { "This device leaves by disconnecting" }
        client.revoke(id)
    }

    /** This device's profiles paired with the account's, for a device waiting at [SyncStage.CHOOSING]. */
    suspend fun firstSyncProposal(): AccountCall<List<ProfilePairing>> = linked { client, _ ->
        firstSync.proposal(client)
    }

    suspend fun answerFirstSync(choices: List<ProfileChoice>) {
        runs.exclusive { firstSync.choose(choices) }
        runs.request()
    }

    /**
     * Leaves the account (D030) at once, cutting short any sync going: what still waits to be sent stays here, and the
     * device keeps all its data, standalone again. The server forgets this device now, or once it can be reached
     * ([Disconnection.tellServer]).
     */
    suspend fun disconnect() {
        runs.interrupting {
            if (connection.state().isLinked) disconnection.disconnect()
        }
    }

    /** A sync the person asked for, which may ask them to unlock the store the device's token is kept in. */
    suspend fun syncNow() {
        connection.allowAskingForToken()
        runs.request()
    }

    /**
     * Whether [check] found the server this device syncs with: the same storage, by its instance, whatever its
     * address. A server that started over, or another one, is not.
     */
    suspend fun isThisServer(check: ServerCheck.Ready): Boolean = connection.state().instanceId == check.instanceId

    /**
     * Follows this device's server to [address], such as a new IP address or domain, keeping the sign-in when
     * the server answering there is the one it syncs with ([isThisServer]), and syncs there. Any other server is
     * refused: joining it is signing in anew, which the person does after disconnecting.
     */
    suspend fun moveServer(address: String): ServerMove {
        val check = checkServer(address)
        if (check !is ServerCheck.Ready) return ServerMove.NotReady(check)
        val moved = runs.exclusive {
            val state = connection.state()
            val same = state.isLinked && state.instanceId == check.instanceId
            if (same) connection.moveTo(check.server)
            same
        }
        if (!moved) return ServerMove.OtherServer
        runs.request()
        return ServerMove.Moved
    }

    /** Forgets why the device stopped syncing once the person has read it. */
    suspend fun dismissNotice() {
        connection.dismissNotice()
    }

    private suspend fun <T> linked(call: suspend (SyncServerClient, DeviceId) -> T): AccountCall<T> {
        val state = connection.state()
        val server = state.server
        val device = state.device
        if (!state.isLinked || server == null || device == null) return AccountCall.NotLinked
        val token = try {
            connection.token() ?: return AccountCall.NotLinked
        } catch (e: IOException) {
            // The call can't be made now; the status says why
            logcat(LogPriority.INFO, e) { "Can't read the sync device token" }
            return AccountCall.Unreachable
        }
        return try {
            AccountCall.Done(call(clients.of(server, token), device))
        } catch (e: SyncFailure.Refused) {
            // A run acts on what the refusal says about the connection, such as this device having been removed.
            runs.request()
            AccountCall.Refused(e.reason)
        } catch (_: SyncFailure) {
            devices.forgetConnected()
            AccountCall.Unreachable
        }
    }
}
