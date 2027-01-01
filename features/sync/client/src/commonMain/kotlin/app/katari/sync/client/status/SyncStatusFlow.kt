package app.katari.sync.client.status

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.network.NetworkState
import app.katari.sync.client.apply.HeldRecords
import app.katari.sync.client.backup.SyncServerDestination
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.connection.SyncConnectionState
import app.katari.sync.client.connection.SyncStage
import app.katari.sync.client.connection.SyncStop
import app.katari.sync.client.file.transfer.FileTransferRule
import app.katari.sync.client.file.transfer.PendingFiles
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.question.Questions
import app.katari.sync.client.record.PendingChanges
import app.katari.sync.client.run.RUNS_SETTLE
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.client.run.SyncStep
import app.katari.sync.client.run.SyncSteps
import app.katari.sync.client.server.SyncServerClients
import app.katari.sync.client.trigger.LiveUpdates
import app.katari.sync.client.trigger.LiveUpdatesState
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.transformLatest
import tachiyomi.domain.backup.service.BackupPreferences
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * [SyncStatus] as it changes, from the connection, the runs, the network, the live channel, the outbox, questions, held
 * records, the files waiting to move and whether automatic backups go to the server.
 */
@Inject
class SyncStatusFlow(
    private val connection: SyncConnection,
    private val clients: SyncServerClients,
    private val runs: SyncRuns,
    private val network: NetworkConnectivity,
    private val pending: PendingChanges,
    private val questions: Questions,
    private val held: HeldRecords,
    private val pendingFiles: PendingFiles,
    private val fileRule: FileTransferRule,
    private val steps: SyncSteps,
    private val preferences: SyncPreferences,
    private val live: LiveUpdates,
    private val backupPreferences: BackupPreferences,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun status(): Flow<SyncStatus> {
        val connectionState = combine(
            connection.states(),
            preferences.paused.changes(),
            backupPreferences.automaticDestinations.changes().map { SyncServerDestination.ID in it },
            ::ConnectionInputs,
        )
        val activity = combine(
            connectionState,
            runs.running.settled(),
            runs.lastOutcome,
            network.state(),
            shownProgress(),
        ) { link, running, outcome, network, progress ->
            Inputs(link.state, link.paused, link.backsUp, running, outcome, network, progress)
        }
        val waiting = combine(held.unreadableKinds(), held.failedCount(), held.aheadCount(), ::Held)
        val behind = connection.states().map { it.server }.distinctUntilChanged()
            .flatMapLatest { server -> server?.let(clients::isBehind) ?: flowOf(false) }
        val filesAndLive = combine(files(), live.states, behind, ::Triple)
        val changes = combine(pending.counts(), runs.underWay, ::Pair)
        return combine(activity, changes, questions.open(), waiting, filesAndLive) {
                inputs,
                (unsent, runUnderWay),
                open,
                waiting,
                (files, liveState, serverIsBehind),
            ->
            val state = inputs.state
            val activityNow = activityOf(inputs, sendsNext = runUnderWay && unsent > 0)
            SyncStatus(
                link = linkOf(state, inputs.backsUp),
                activity = activityNow,
                unsent = if (state.syncs) unsent else 0,
                unsentBecause = unsentReason(state, activityNow).takeIf { state.syncs && unsent > 0 },
                questions = if (state.syncs) open else emptyList(),
                heldKinds = if (state.syncs) waiting.kinds else emptyList(),
                heldAside = if (state.syncs) waiting.failed else 0,
                heldAhead = if (state.syncs) waiting.ahead else 0,
                files = if (state.syncs) files else SyncStatus.Files.NONE,
                live = liveState.takeUnless {
                    it == LiveUpdatesState.NOT_WORKING &&
                        (activityNow is SyncStatus.Activity.Unreachable || activityNow == SyncStatus.Activity.Offline)
                } ?: LiveUpdatesState.CLOSED,
                serverIsBehind = state.syncs && serverIsBehind,
                libraryIsComing = state.syncs && state.stageTarget > 0 &&
                    (state.stage.movesLibrary || state.stage == SyncStage.CHOOSING),
            )
        }.distinctUntilChanged()
    }

    /** Whether runs are going, kept true for [RUNS_SETTLE] after one ends. A new collector sees the current value at once. */
    private fun Flow<Boolean>.settled(): Flow<Boolean> = channelFlow {
        var shown: Boolean? = null
        collectLatest { running ->
            if (!running && shown == true) delay(RUNS_SETTLE)
            shown = running
            send(running)
        }
    }

    private fun files(): Flow<SyncStatus.Files> = combine(
        pendingFiles.uploads(),
        combine(pendingFiles.refusedAsTooLarge(), pendingFiles.waitingForRoom(), ::Pair),
        pendingFiles.downloads(),
        pendingFiles.missingOnServer(),
        fileRule.allows(),
    ) { uploads, (refused, waitingForRoom), downloads, missing, allowed ->
        SyncStatus.Files(
            toUpload = uploads,
            refusedAsTooLarge = refused,
            waitingForRoom = waitingForRoom,
            toDownload = downloads,
            missingOnServer = missing,
            waitingForWifi = !allowed && uploads + downloads > 0,
        )
    }

    private class Held(val kinds: List<String>, val failed: Long, val ahead: Long)

    /**
     * How far a download and the run's step got, as the status shows them, changing only as what is shown does and at
     * most every [PROGRESS_EVERY], as other work's progress notifications do: a step can move hundreds of times a
     * minute. Screens show each change, and let accessibility services read them less often still.
     */
    private fun shownProgress(): Flow<ShownProgress> = combine(
        connection.states().map(::downloadPercent).distinctUntilChanged(),
        namedStep(),
        ::ShownProgress,
    )
        .distinctUntilChanged()
        .conflate()
        .transform {
            emit(it)
            delay(PROGRESS_EVERY)
        }
        .distinctUntilChanged()

    /** The run's step, once the run has lasted long enough for it to be named ([SyncSteps.shownFrom]). */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun namedStep(): Flow<SyncStep?> = steps.step
        .map { it?.shown() }
        .distinctUntilChanged()
        .transformLatest { step ->
            val wait = steps.shownFrom - Clock.System.now().toEpochMilliseconds()
            if (step != null && wait > 0) {
                emit(null)
                delay(wait)
            }
            emit(step)
        }
        .distinctUntilChanged()

    private data class ShownProgress(val download: Int?, val step: SyncStep?)

    private class ConnectionInputs(val state: SyncConnectionState, val paused: Boolean, val backsUp: Boolean)

    private class Inputs(
        val state: SyncConnectionState,
        val paused: Boolean,
        val backsUp: Boolean,
        val running: Boolean,
        val outcome: SyncOutcome,
        val network: NetworkState,
        val progress: ShownProgress,
    )

    private fun linkOf(state: SyncConnectionState, backsUp: Boolean): SyncStatus.Link {
        val server = state.server
        return when {
            state.syncs && server != null -> SyncStatus.Link.Linked(server, state.accountName, state.stopped)
            state.isLinked && server != null ->
                SyncStatus.Link.NotSyncing(server, state.accountName, state.stopped, backsUp)
            state.stopped == SyncStop.REMOVED || state.stopped == SyncStop.ACCOUNT_DISABLED ->
                SyncStatus.Link.Ended(state.stopped, server, state.accountName)
            else -> SyncStatus.Link.NotSetUp(lastServer = server)
        }
    }

    /** [sendsNext] while changes wait and a run that will send them is under way, though not with the server yet. */
    private fun activityOf(inputs: Inputs, sendsNext: Boolean): SyncStatus.Activity {
        val state = inputs.state
        val unreachableSince = state.unreachableSince
        return when {
            !state.syncs -> SyncStatus.Activity.Idle
            // A stop that checks again shows a run asking, so its Check again waits for the answer
            state.stopped != null -> if (inputs.running) SyncStatus.Activity.Syncing(null) else SyncStatus.Activity.Idle
            inputs.paused -> SyncStatus.Activity.Paused
            state.stage == SyncStage.CHOOSING -> SyncStatus.Activity.WaitingForChoices
            // A run trying again doesn't make a server found unreachable any closer: that shows until one answers
            inputs.running && unreachableSince == null ->
                SyncStatus.Activity.Syncing(inputs.progress.download, inputs.progress.step, state.catchingUp)
            !inputs.network.hasNetwork -> SyncStatus.Activity.Offline
            inputs.outcome == SyncOutcome.FAILED -> SyncStatus.Activity.Failed(state.lastSyncedAt)
            inputs.outcome == SyncOutcome.TOKEN_UNREADABLE -> SyncStatus.Activity.TokenUnreadable
            unreachableSince != null -> SyncStatus.Activity.Unreachable(unreachableSince)
            inputs.outcome == SyncOutcome.WAITING_FOR_WIFI && state.stage == SyncStage.DOWNLOADING ->
                SyncStatus.Activity.WaitingForWifi
            inputs.outcome == SyncOutcome.WAITING_FOR_WIFI -> SyncStatus.Activity.ChangesWaitForWifi
            state.stage != SyncStage.READY ->
                SyncStatus.Activity.Syncing(inputs.progress.download, catchingUp = state.catchingUp)
            inputs.outcome == SyncOutcome.UNFINISHED -> SyncStatus.Activity.Unfinished
            // Otherwise an edit made while up to date would show as one left behind until its run calls the server
            sendsNext -> SyncStatus.Activity.Syncing(percent = null)
            else -> SyncStatus.Activity.UpToDate(state.lastSyncedAt)
        }
    }

    // A resync that leaves deletions out is a device that was away too long, not a server that lost anything
    private val SyncConnectionState.catchingUp: Boolean get() = stage == SyncStage.RESYNC

    private fun downloadPercent(state: SyncConnectionState): Int? {
        if (!state.stage.isDownloading || state.stageTarget <= 0) return null
        return (state.position * 100 / state.stageTarget).coerceIn(0, 100).toInt()
    }

    private fun unsentReason(state: SyncConnectionState, activity: SyncStatus.Activity): SyncStatus.UnsentReason? =
        when {
            state.stopped != null -> SyncStatus.UnsentReason.STOPPED
            activity == SyncStatus.Activity.Paused -> SyncStatus.UnsentReason.PAUSED
            activity == SyncStatus.Activity.ChangesWaitForWifi -> SyncStatus.UnsentReason.WAITING_FOR_WIFI
            activity == SyncStatus.Activity.Offline -> SyncStatus.UnsentReason.NO_CONNECTION
            activity is SyncStatus.Activity.Unreachable -> SyncStatus.UnsentReason.SERVER_UNREACHABLE
            else -> null
        }

    private companion object {
        val PROGRESS_EVERY = 500.milliseconds
    }
}
