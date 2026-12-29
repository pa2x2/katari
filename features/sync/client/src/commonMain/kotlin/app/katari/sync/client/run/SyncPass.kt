package app.katari.sync.client.run

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.sync.client.account.DeviceDirectory
import app.katari.sync.client.account.Disconnection
import app.katari.sync.client.apply.IncomingRecords
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.connection.SyncConnectionState
import app.katari.sync.client.connection.SyncStage
import app.katari.sync.client.connection.SyncStop
import app.katari.sync.client.file.capture.FileCapture
import app.katari.sync.client.file.transfer.FilePlacement
import app.katari.sync.client.file.transfer.FileTransferRule
import app.katari.sync.client.file.transfer.FileUploads
import app.katari.sync.client.firstsync.FirstSyncSteps
import app.katari.sync.client.handoff.EntryHandOff
import app.katari.sync.client.kind.replacement.carry.ProfileMoveCarrying
import app.katari.sync.client.localsource.row.LocalTitleRows
import app.katari.sync.client.message.MessageInbox
import app.katari.sync.client.message.MessageOutbox
import app.katari.sync.client.outbox.ClockCorrection
import app.katari.sync.client.outbox.OutboxDrain
import app.katari.sync.client.part.ChoiceFollowing
import app.katari.sync.client.part.DeviceChoices
import app.katari.sync.client.part.ProfileArrivals
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.record.ChangeTransferRule
import app.katari.sync.client.record.PendingChanges
import app.katari.sync.client.record.UngroupedRecords
import app.katari.sync.client.removal.ArrivedRemovals
import app.katari.sync.client.restore.RollbackRows
import app.katari.sync.client.resync.FullResync
import app.katari.sync.client.server.Refusal
import app.katari.sync.client.server.SyncFailure
import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.client.server.SyncServerClients
import app.katari.sync.client.server.compatibility
import app.katari.sync.client.setting.capture.SettingsCapture
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.server.ServerInfo
import app.katari.sync.protocol.version.ProtocolCompatibility
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.IOException

/**
 * One sync run ([SyncRuns] keeps them to one at a time).
 *
 * A ready device first records the edits made here ([record]), whatever keeps the run from sending them: then they
 * count as waiting to be sent, and Disconnect warns of them, while syncing is paused or stopped or the server can't be
 * reached. While the person paused syncing, that is all a run does.
 *
 * Messages waiting to go to the account's other devices ([MessageOutbox]) go first, whatever stage the device is at
 * and on any network, so a run that has a long way to go doesn't hold them up.
 *
 * A device still joining its account goes on with its first sync ([FirstSyncSteps]), one stored stage after another,
 * and pushes nothing until it has taken the account's records, so what it held before merges with them first. A
 * device whose server turned out lost or restored resyncs in full ([FullResync]) before anything else; where changes
 * wait for Wi-Fi ([ChangeTransferRule]), so does the resync, once the run has taken what step 1 below takes.
 *
 * The messages waiting for a device that is ready or resyncs ([MessageInbox]) are fetched alongside the rest of its
 * run, on any network too, as nothing in it waits for them: a request they bring that names an entry not here yet
 * waits for it ([app.katari.sync.client.downloadrequest.DownloadRequestInbox]). A server that never answers still fails
 * the run within that small call's time limit, which ends the calls beside it.
 *
 * An entry opened while a run downloads or exchanges is fetched beside that ([EntryHandOff.fetchOpened]), as a first
 * download can take minutes.
 *
 * A device that is ready runs, in this order:
 * 1. Records stored before an update that keeps their groups get them ([UngroupedRecords]), a batch at a time, so the
 *    first migration applied after it doesn't read every record while every other write waits. Then the entries it
 *    was asked about first ([EntryHandOff]), so their progress is here before anything else. Where changes wait for
 *    Wi-Fi ([ChangeTransferRule]), the run ends here.
 * 2. Edits a clock that ran ahead dated ahead, once it is right again ([ClockCorrection]). Then every page after its
 *    position, then the records held for later, which those pages may have made applicable, and
 *    the removals among them, few or once the person agrees ([ArrivedRemovals]).
 * 3. The settings and files heard but not recorded yet ([SettingsCapture.flush], [FileCapture.flush]), the outbox
 *    drained, and every change pushed.
 *    Pulling first (D021) means the push is based on the newest copies, so it is rarely refused as stale; one that is
 *    refused is pulled, merged and pushed again, a few rounds at most, then left for a later run. Records naming a
 *    custom cover or font go once the server has the file ([PushChanges]).
 * 4. Files: those queued for upload that no pushed record took along, such as after a full resync, and then the files
 *    the applied records name that aren't in place here yet ([FilePlacement]). A file that can't move now, for want
 *    of Wi-Fi or of an answer, waits for a later run without holding back any record.
 *
 * A run that leaves changes or files it could send or fetch now, refused as stale every round or cut off from the
 * server while files moved, ends [SyncOutcome.UNFINISHED], and one is run again later. So does one that can't read the
 * device's token now ([SyncOutcome.TOKEN_UNREADABLE]): only a token that isn't saved means signing in again.
 *
 * Every page, and the changes each push had acknowledged, are committed as they arrive, so a run cut off anywhere
 * loses nothing and the next one carries on. Steps that can take a while say how far they got ([SyncSteps]). A
 * refusal that means the device left its account ends the connection ([Disconnection]); one that means the device
 * must sign in again, or that one side needs an update, stops syncing until then ([SyncStop]) while capture goes on.
 */
@Inject
class SyncPass(
    private val connection: SyncConnection,
    private val clients: SyncServerClients,
    private val network: NetworkConnectivity,
    private val preferences: SyncPreferences,
    private val firstSync: FirstSyncSteps,
    private val resync: FullResync,
    private val pull: PullChanges,
    private val push: PushChanges,
    private val incoming: IncomingRecords,
    private val removals: ArrivedRemovals,
    private val pending: PendingChanges,
    private val settings: SettingsCapture,
    private val fileCapture: FileCapture,
    private val drain: OutboxDrain,
    private val localRows: LocalTitleRows,
    private val uploads: FileUploads,
    private val placement: FilePlacement,
    private val handOff: EntryHandOff,
    private val disconnection: Disconnection,
    private val steps: SyncSteps,
    private val ungrouped: UngroupedRecords,
    private val messageOutbox: MessageOutbox,
    private val messageInbox: MessageInbox,
    private val changeRule: ChangeTransferRule,
    private val fileRule: FileTransferRule,
    private val deviceChoices: DeviceChoices,
    private val profileArrivals: ProfileArrivals,
    private val choices: ChoiceFollowing,
    private val moves: ProfileMoveCarrying,
    private val devices: DeviceDirectory,
    private val rollback: RollbackRows,
    private val clock: ClockCorrection,
    // Taken after the first run that synced: a listener may send messages, and sending needs the runs that need this
    private val syncedListeners: Lazy<Set<SyncedListener>>,
) {
    /**
     * Runs [request], calling [working] once it is found to have work to do with the server: a run that stops before,
     * as one asked for after edits that were sync's own writes does, never reads as syncing.
     */
    suspend fun run(request: SyncRequest, working: () -> Unit = {}): SyncOutcome {
        var outcome = SyncOutcome.FAILED
        try {
            outcome = attempt(request, working)
            return outcome
        } finally {
            // However the run ended, no entry it was asked to fetch first is left being checked (D052)
            handOff.settle(request.entriesFirst, reached = outcome.pulledAll || outcome == SyncOutcome.IDLE)
            if (outcome.pulledAll) {
                handOff.pulled()
                tellSynced()
            }
        }
    }

    private fun tellSynced() {
        syncedListeners.value.forEach { listener ->
            try {
                listener.onSynced()
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "A listener to synced runs failed" }
            }
        }
    }

    private suspend fun attempt(request: SyncRequest, working: () -> Unit): SyncOutcome {
        rollback.undoLeftOver()
        val state = connection.state()
        if (!state.isLinked) return SyncOutcome.IDLE
        if (state.syncs && state.stage == SyncStage.READY) record()
        if ((state.syncs && preferences.paused.get()) || !resumes(state)) return SyncOutcome.IDLE
        // A stopped device asks the server again when the app comes to the front, once a day and when asked to, not
        // after every edit made here; edits mean nothing to one that doesn't sync
        if ((state.stopped != null || !state.syncs) && request.onlyIfChanged) return SyncOutcome.IDLE
        if (request.onlyIfChanged && request.entriesFirst.isEmpty() && state.stage == SyncStage.READY) {
            if (!hasChanges()) return SyncOutcome.IDLE
        }
        // An entry asked for by opening it is being checked already, or was told unreachable while this run waited
        handOff.checking(request.entriesFirst.filterNot { it in handOff.checks.value })
        if (!network.current().hasNetwork) {
            handOff.unreachable(request.entriesFirst)
            devices.forgetConnected()
            return SyncOutcome.OFFLINE
        }
        val token = try {
            connection.token()
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e) { "Can't read the sync device token now" }
            handOff.unreachable(request.entriesFirst)
            return SyncOutcome.TOKEN_UNREADABLE
        }
        if (token == null) {
            connection.stop(SyncStop.SIGN_IN_AGAIN)
            return SyncOutcome.IDLE
        }
        working()
        val client = clients.of(checkNotNull(state.server), token)
        var info: ServerInfo? = null
        return try {
            coroutineScope {
                // A server is reachable from its first answer, not only once the run is done, which a large pull makes
                // long; a ready device's run asks for no info, so any of its calls may answer first
                val heard = launch {
                    client.awaitAnswer()
                    connection.reached(synced = false)
                }
                runOn(client, state, request) { info = it }.also {
                    if (client.answered) heard.join() else heard.cancel()
                }
            }
        } catch (e: SyncFailure.Refused) {
            handOff.unreachable(request.entriesFirst)
            // The instance names the server's storage: another one means it started over and the account went with it.
            // A ready device's run didn't ask for it; when it can't now, the next run decides, keeping the token.
            val instance = if (e.reason == Refusal.TokenNotAccepted && info == null) {
                try {
                    client.info().instanceId
                } catch (failure: SyncFailure) {
                    return notReached(failure, request, client)
                }
            } else {
                info?.instanceId
            }
            refused(e.reason, serverStartedOver = instance != null && instance != state.instanceId)
        } catch (e: SyncFailure) {
            notReached(e, request, client)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A failure here, such as a change that can't be applied, is not the server's: one that answered is
            // reachable, so the run is reported as failed rather than as an unreachable server.
            if (client.answered) connection.reached(synced = false)
            throw e
        }
    }

    /** The calls of a run made with the device's [client]; [onInfo] hears the server's info when the run asks for it. */
    private suspend fun runOn(
        client: SyncServerClient,
        state: SyncConnectionState,
        request: SyncRequest,
        onInfo: (ServerInfo) -> Unit,
    ): SyncOutcome {
        // Also how a server that takes connections but never answers is found within a small call's time limit, before
        // a page of records waits the long ones. A ready device needs nothing else from it: the messages its run
        // fetches are as small a call, whose failure ends the calls beside it, so its runs leave it out and save a
        // round trip.
        if (!state.isReadyToExchange) {
            val info = client.info().also(onInfo)
            if (state.stopped.isVersionStop() && !speaksThisApp(info)) return SyncOutcome.IDLE
            if (!state.syncs) return checkKeepsBackups(client, state)
        }
        messageOutbox.deliver(client)
        return stages(client, checkNotNull(state.device), request).also { outcome ->
            // The server took the device's calls again, so its account was enabled
            if (state.stopped == SyncStop.ACCOUNT_DISABLED) connection.stop(null)
            connection.reached(synced = outcome == SyncOutcome.SYNCED)
        }
    }

    /**
     * A device that only keeps backups in its account syncs nothing; its run makes one call the server answers for
     * this device, which tells it, as a sync would, that it was removed, has to sign in again or its account was
     * disabled.
     */
    private suspend fun checkKeepsBackups(client: SyncServerClient, state: SyncConnectionState): SyncOutcome {
        val _ = client.devices()
        if (state.stopped == SyncStop.ACCOUNT_DISABLED) connection.stop(null)
        return SyncOutcome.IDLE
    }

    private suspend fun notReached(e: SyncFailure, request: SyncRequest, client: SyncServerClient): SyncOutcome {
        logcat(LogPriority.INFO, e) { "Sync server not reached" }
        handOff.unreachable(request.entriesFirst)
        // One that answered earlier in the run is unreachable from now, not from a run before
        if (client.answered) connection.reached(synced = false)
        connection.unreachable()
        devices.forgetConnected()
        return SyncOutcome.UNREACHABLE
    }

    private val SyncStage.takesMessages: Boolean
        get() = this == SyncStage.READY || this == SyncStage.RESYNC || this == SyncStage.RESYNC_WITHOUT_DELETIONS

    private val SyncConnectionState.isReadyToExchange: Boolean
        get() = syncs && stopped == null && stage == SyncStage.READY

    /** Whether a device that stopped syncing for [SyncConnectionState.stopped] asks the server again now. */
    private fun resumes(state: SyncConnectionState): Boolean = state.stopped?.checksAgain ?: true

    private fun SyncStop?.isVersionStop(): Boolean = this == SyncStop.APP_TOO_OLD || this == SyncStop.SERVER_TOO_OLD

    /**
     * Whether the server and this app have a protocol version in common again, after the app or the server was updated, or the
     * server went back to an older version; ends the stop when it does.
     */
    private suspend fun speaksThisApp(info: ServerInfo): Boolean {
        val compatibility = info.protocolVersions.compatibility()
        if (compatibility == ProtocolCompatibility.SUPPORTED) connection.stop(null)
        return compatibility == ProtocolCompatibility.SUPPORTED
    }

    private suspend fun stages(client: SyncServerClient, device: DeviceId, request: SyncRequest): SyncOutcome =
        coroutineScope {
            // Beside the stages rather than in one, so a resync found needed midway doesn't cut the fetch off
            var messages: Job? = null
            repeat(MAX_STAGES) {
                val state = connection.state()
                if (messages == null && state.stage.takesMessages) messages = launch { messageInbox.fetch(client) }
                stage(client, device, request, state)?.let { return@coroutineScope it }
            }
            logcat(LogPriority.ERROR) { "Sync stages didn't settle" }
            SyncOutcome.FAILED
        }

    /** Runs the stage the device is at, returning how the run ended, or null when it goes on to the next stage. */
    private suspend fun stage(
        client: SyncServerClient,
        device: DeviceId,
        request: SyncRequest,
        state: SyncConnectionState,
    ): SyncOutcome? {
        try {
            when (state.stage) {
                SyncStage.JOINING -> firstSync.join(client)
                SyncStage.CHOOSING -> return SyncOutcome.IDLE
                SyncStage.RECORDING -> steps.step(SyncStep.Kind.PREPARING) { firstSync.recordRows(it) }
                SyncStage.RECORDING_KEPT -> steps.step(SyncStep.Kind.PREPARING) { firstSync.recordKept(it) }
                SyncStage.DOWNLOADING -> {
                    if (waitsForWifi(state)) return SyncOutcome.WAITING_FOR_WIFI
                    takingOpened(client, device) { pull.pullAll(client, device, liveOnly = true) }
                    resync.finishDownload(state.downloadRestartedAs)
                }
                SyncStage.SETTINGS -> firstSync.recordSettings()
                SyncStage.RESYNC, SyncStage.RESYNC_WITHOUT_DELETIONS -> {
                    if (!changeRule.allowsNow()) {
                        takeOnAnyNetwork(client, device, request)
                        return SyncOutcome.WAITING_FOR_WIFI
                    }
                    takingOpened(client, device) {
                        pull.pullAll(client, device, liveOnly = state.stage == SyncStage.RESYNC_WITHOUT_DELETIONS)
                    }
                    resync.finish(state.stage)
                }
                SyncStage.READY -> return exchange(client, device, request)
            }
        } catch (e: ResyncNeeded) {
            val server = e.server ?: client.snapshot().server
            // A position refused by another instance means nothing there, whatever the refusal said
            val reason = if (state.instanceId != null && server.instanceId != state.instanceId) {
                SyncStage.RESYNC
            } else {
                e.stage
            }
            logcat(LogPriority.WARN) { "The sync server can't continue from this device's position ($reason)" }
            when (state.stage) {
                // A first download takes the server's records from the start instead, and still goes on to the
                // device's settings after
                SyncStage.DOWNLOADING -> resync.restartDownload(reason, server)
                // A resync after a lost or restored server stays one: resyncing without deletions deletes what the
                // server doesn't send back, which is what it lost
                SyncStage.RESYNC -> resync.start(SyncStage.RESYNC, server)
                else -> resync.start(reason, server)
            }
        }
        return null
    }

    private suspend fun exchange(client: SyncServerClient, device: DeviceId, request: SyncRequest): SyncOutcome {
        takeOnAnyNetwork(client, device, request)
        if (!changeRule.allowsNow()) return SyncOutcome.WAITING_FOR_WIFI
        return takingOpened(client, device) { exchangeAll(client, device) }
    }

    private suspend fun exchangeAll(client: SyncServerClient, device: DeviceId): SyncOutcome {
        if (clock.isNeeded()) clock.correct(client.info().time)
        steps.step(SyncStep.Kind.DOWNLOADING_CHANGES) { progress ->
            val from = connection.state().position
            pull.pullAll(client, device, liveOnly = false) { position, sequence ->
                progress(position - from, sequence - from)
            }
        }
        incoming.retryHeld()
        removals.settle()
        deviceChoices.publish()
        var left = PushChanges.Left(stale = false, waitsForFiles = false)
        steps.step(SyncStep.Kind.UPLOADING_RECORDS) { progress ->
            var sent = 0L
            // The files records wait for, named while they upload, the records named again once taken
            val files = steps.progressOf(SyncStep.Kind.UPLOADING_FILES)
            run rounds@{
                repeat(PUSH_ROUNDS) { round ->
                    record()
                    val total = sent + pending.count()
                    progress(sent, total)
                    left = push.pushAll(client, afterPull = round > 0, onFiles = files) { taken ->
                        sent += taken
                        progress(sent, total)
                    }
                    if (!left.stale) return@rounds
                    pull.pullAll(client, device, liveOnly = false)
                    removals.settle()
                }
            }
        }
        localRows.agree()
        val filesMoved = moveFiles(client)
        // A later run can send what this one left when the server kept refusing it as stale, or when files may move, as
        // with a change naming a file whose bytes changed while they were uploaded
        val changesLeft = (left.stale && pending.count() > 0) || (left.waitsForFiles && fileRule.allowsNow())
        return if (filesMoved && !changesLeft) SyncOutcome.SYNCED else SyncOutcome.UNFINISHED
    }

    /** Runs [block], which may take minutes, with the entries opened meanwhile fetched beside it. */
    private suspend fun <T> takingOpened(client: SyncServerClient, device: DeviceId, block: suspend () -> T): T =
        coroutineScope {
            val opened = launch {
                handOff.fetchOpened(client, device) {
                    // A download from the start learns only of deletions made after its first page was asked for, so
                    // a record taken before then could stay here though it was deleted in between
                    connection.states().first { it.stage == SyncStage.READY || it.position > 0 }.position
                }
            }
            try {
                block()
            } finally {
                opened.cancel()
            }
        }

    /** Step 1 of a device that is ready, which a resync waiting for Wi-Fi takes too. */
    private suspend fun takeOnAnyNetwork(client: SyncServerClient, device: DeviceId, request: SyncRequest) {
        ungrouped.fill()
        if (request.entriesFirst.isNotEmpty()) {
            handOff.fetchFirst(client, device, request.entriesFirst, after = connection.state().position)
        }
    }

    /** Returns false when the server stopped answering midway. */
    private suspend fun moveFiles(client: SyncServerClient): Boolean {
        try {
            steps.step(SyncStep.Kind.UPLOADING_FILES) { progress -> uploads.offerQueued(client, progress) }
            steps.step(SyncStep.Kind.DOWNLOADING_FILES) { progress -> placement.place(client, progress) }
            return true
        } catch (e: SyncFailure.Refused) {
            throw e
        } catch (e: SyncFailure) {
            // The records are synced; the files wait for the run tried again.
            logcat(LogPriority.INFO, e) { "Synced files not moved" }
            return false
        }
    }

    private suspend fun refused(reason: Refusal, serverStartedOver: Boolean): SyncOutcome {
        when (reason) {
            Refusal.TokenNotAccepted -> {
                connection.forgetToken()
                connection.stop(if (serverStartedOver) SyncStop.SERVER_RESET else SyncStop.SIGN_IN_AGAIN)
            }
            Refusal.DeviceRemoved -> disconnection.leave(SyncStop.REMOVED)
            Refusal.AccountDisabled -> connection.stop(SyncStop.ACCOUNT_DISABLED)
            is Refusal.Incompatible -> connection.stop(
                if (reason.compatibility == ProtocolCompatibility.APP_TOO_OLD) {
                    SyncStop.APP_TOO_OLD
                } else {
                    SyncStop.SERVER_TOO_OLD
                },
            )
            Refusal.NotAccepted, is Refusal.Throttled, Refusal.UsernameTaken, Refusal.CredentialsBreakRules,
            Refusal.PositionExpired, Refusal.PositionUnknown, Refusal.FileTooLarge, Refusal.StorageFull,
            -> {
                logcat(LogPriority.WARN) { "Sync refused unexpectedly: $reason" }
                return SyncOutcome.FAILED
            }
        }
        return SyncOutcome.IDLE
    }

    private suspend fun waitsForWifi(state: SyncConnectionState): Boolean =
        state.stageTarget > 0 && !preferences.useMobileData.get() && !network.current().countsAsWifi

    private suspend fun hasChanges(): Boolean = pending.count() > 0 || messageOutbox.count() > 0

    /**
     * Goes on with profiles switched on that aren't all here ([ProfileArrivals]) and choices the records here don't
     * follow yet ([ChoiceFollowing]), turns the settings and files heard and
     * the outbox into changes ready to send, with everything the titles moved to another profile had
     * ([ProfileMoveCarrying]), and takes in what the account holds of local titles that got rows here
     * ([LocalTitleRows]), which only reads and writes the local database. Only a
     * ready device does: one still in its first sync keeps its edits in the outbox until its profiles are paired with
     * the account's, which can change the keys they are recorded under (D066).
     */
    private suspend fun record() {
        profileArrivals.finish()
        choices.finish()
        settings.flush()
        fileCapture.flush()
        drainAll()
        moves.carryMovesMadeHere()
        localRows.settle()
    }

    private suspend fun drainAll() {
        do {
            val drained = drain.drain()
        } while (drained > 0)
    }

    private companion object {
        // Joining, choosing or recording, downloading, settings, ready, and a resync or two on the way.
        const val MAX_STAGES = 10
        const val PUSH_ROUNDS = 3
    }
}
