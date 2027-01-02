package app.katari.sync.client.trigger

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.profiles.core.ProfileStore
import app.katari.sync.client.account.DeviceListFollowing
import app.katari.sync.client.account.Disconnection
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.connection.SyncStage
import app.katari.sync.client.file.transfer.FileTransferRule
import app.katari.sync.client.handoff.EntryHandOff
import app.katari.sync.client.localsource.LocalTitleUpkeep
import app.katari.sync.client.localsource.send.LocalSendingProgress
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.record.ChangeTransferRule
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.run.SyncRequest
import app.katari.sync.client.run.SyncRuns
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import tachiyomi.data.DatabaseHandler
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * When sync runs (D021), on every platform; the platforms call in when the app opens or closes and when it comes to the
 * front or leaves it, and the readers and the player when a period of reading or watching was recorded. A desktop app
 * stays open while its window is minimized or behind others; on Android the two go together.
 *
 * - A local edit: a run at once, and while edits keep coming, as a library update's do, at most every couple of
 *   seconds ([RunPacing]). Marking 200 chapters read is one write, so one push. Reading position counts as an edit.
 * - Leaving or pausing a reader or the player, and the app leaving the front (screen off, another app): the
 *   platform's hand-off work ([SyncBackgroundWork.handOff]), which finishes in the background and retries until the
 *   server has it.
 * - The app coming to the front: a run that fetches the entry Resume continues first (D052), then pulls and pushes.
 * - While open: the live channel ([LiveUpdates]), which also keeps the account's device list current
 *   ([DeviceListFollowing]).
 * - In the background: the platform's periodic work while background sync is on, at the interval the person chose.
 *   With instant updates on as well, the platform keeps the app running and the live channel open
 *   ([SyncBackgroundAccess.keepConnected]); the periodic work goes on under it, for when the channel can't.
 * - Syncing resumed, or Wi-Fi reached or mobile data allowed while changes, files or a first download wait for it: a
 *   run, for what waited.
 * - A network back after a run found none ([SyncOutcome.OFFLINE]): a run, even where changes still wait for Wi-Fi, for
 *   the messages between devices, which go on any network.
 * - A run that couldn't reach the server or failed, while the app is open: a run after a backoff, or as soon as the
 *   device moves to another network, as only some reach a server at home. The live channel may be fine all the while,
 *   and then nothing else would try again.
 * - A long run, moving the whole library in a first sync or a full resync: the platform's work for it, which shows its
 *   progress and goes on when the app leaves the front.
 * - A run that left work, or couldn't read the device's token ([SyncOutcome.leavesWork]): the platform's retry work
 *   ([SyncBackgroundWork.retry]), which backs off while runs keep leaving it.
 * - Files of local titles, beside the runs while the device syncs them ([LocalTitleUpkeep]).
 * - Syncing stopped in a way the server may end, such as a disabled account or a protocol version mismatch
 *   ([app.katari.sync.client.connection.SyncStop.checksAgain]): a run once a day while the app is open, besides the
 *   one each time it comes to the front.
 *
 * None of it runs while the device doesn't sync with an account (D001); while syncing is paused, runs end at once. The
 * one call a device that doesn't sync makes is to tell its server, each time the app comes to the front, of a registration it
 * disconnected while the server couldn't be reached ([Disconnection.tellServer]).
 */
@Inject
@SingleIn(AppScope::class)
class SyncTriggers(
    private val runs: SyncRuns,
    private val live: LiveUpdates,
    private val localChanges: LocalChanges,
    private val work: SyncBackgroundWork,
    private val connection: SyncConnection,
    private val preferences: SyncPreferences,
    private val handler: DatabaseHandler,
    private val profileStore: ProfileStore,
    private val handOff: EntryHandOff,
    private val changeRule: ChangeTransferRule,
    private val fileRule: FileTransferRule,
    private val deviceList: DeviceListFollowing,
    private val disconnection: Disconnection,
    private val localTitles: LocalTitleUpkeep,
    private val localProgress: LocalSendingProgress,
    private val network: NetworkConnectivity,
    private val access: SyncBackgroundAccess? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isOpen = MutableStateFlow(false)
    private val isConnectedInBackground = MutableStateFlow(false)
    private var started = false

    /** Starts the triggers that watch by themselves, once a process, after capture has resumed. */
    fun start() {
        synchronized(this) {
            if (started) return
            started = true
        }
        val syncing = connection.states().map { it.syncs }.distinctUntilChanged()
        val listening = combine(isOpen, isConnectedInBackground) { open, connected -> open || connected }
        scope.launch { live.wanted(listening).collectLatest { wanted -> if (wanted) live.listen() } }
        scope.launch {
            combine(syncing, listening) { syncs, listens -> syncs && listens }
                .distinctUntilChanged()
                .collectLatest { triesAgain -> if (triesAgain) tryAgainWhenNotReached() }
        }
        scope.launch { syncing.collectLatest { syncs -> if (syncs) sendLocalEdits() } }
        scope.launch { syncing.collectLatest { syncs -> if (syncs) deviceList.follow() } }
        scope.launch { movesLocalTitles().collectLatest { moves -> if (moves) moveLocalTitles() } }
        scope.launch { movesLocalTitles().collect { moves -> if (!moves) work.dropLocalTitles() } }
        scope.launch {
            connection.states().map { state -> state.stage.takeIf { state.syncs && it.movesLibrary } }
                .distinctUntilChanged { old, new -> (old == null) == (new == null) }
                .collectLatest { stage -> if (stage != null) keepLongRun(stage) }
        }
        scope.launch { syncing.collect { syncs -> if (!syncs) work.dropLongRun() } }
        scope.launch {
            combine(
                syncing,
                preferences.syncInBackground.changes(),
                preferences.paused.changes(),
                preferences.backgroundInterval.changes(),
            ) { syncs, inBackground, paused, minutes ->
                (syncs && inBackground && !paused) to minutes.minutes
            }
                .distinctUntilChanged()
                .collect { (enabled, every) -> work.schedulePeriodic(enabled, every) }
        }
        scope.launch {
            combine(
                syncing,
                preferences.syncInBackground.changes(),
                preferences.instant.changes(),
                preferences.paused.changes(),
                isOpen,
            ) { syncs, inBackground, instant, paused, open ->
                (syncs && inBackground && instant && !paused) to open
            }
                .distinctUntilChanged()
                // Told again whenever the app opens: a platform may only let the app start it from the front
                .collect { (connected, _) -> access?.keepConnected(connected) }
        }
        scope.launch { runs.ends.collect { outcome -> if (outcome.leavesWork) work.retry() } }
        scope.launch {
            connection.states().map { it.syncs && it.stopped?.checksAgain == true }
                .distinctUntilChanged()
                .collectLatest { waiting ->
                    while (waiting) {
                        delay(1.days)
                        runs.request(SyncRequest())
                    }
                }
        }
        // What waited for syncing to resume, or for Wi-Fi, goes as soon as it may: changes by their rule, and files and
        // a first download, which mobile data is allowed for apart, by theirs
        listOf(changeRule.allows(), fileRule.allows()).forEach { allows ->
            scope.launch {
                combine(syncing, preferences.paused.changes(), allows) { syncs, paused, allowed ->
                    syncs && !paused && allowed
                }
                    .distinctUntilChanged()
                    .drop(1)
                    .collect { mayGo -> if (mayGo) runs.request(SyncRequest()) }
            }
        }
        // Told by the outcome rather than by the network going away, which a network back at once may hide
        scope.launch {
            combine(runs.lastOutcome, network.state()) { outcome, state ->
                outcome == SyncOutcome.OFFLINE && state.hasNetwork
            }
                .distinctUntilChanged()
                .collect { networkBack -> if (networkBack) runs.request(SyncRequest()) }
        }
    }

    private fun movesLocalTitles(): Flow<Boolean> = combine(
        connection.states(),
        preferences.paused.changes(),
        preferences.choicesChanges(),
    ) { state, paused, choices ->
        state.syncs && state.stage == SyncStage.READY && state.stopped == null && !paused &&
            choices.syncs(DataGroup.LOCAL_SOURCE)
    }.distinctUntilChanged()

    private suspend fun moveLocalTitles() = coroutineScope {
        launch { localTitles.follow() }
        localProgress.changes()
            .map { it.totalBytes - it.sentBytes > LONG_SENDING }
            .distinctUntilChanged()
            .collect { takesLong -> if (takesLong) work.sendLocalTitles() }
    }

    /** Ends what [start] started and waits for it, as a test device does before its database closes. */
    internal suspend fun stop() {
        scope.coroutineContext.job.cancelAndJoin()
    }

    fun appOpened() {
        isOpen.value = true
    }

    fun appClosed() {
        isOpen.value = false
    }

    /** The platform keeps the app running for the live channel ([SyncBackgroundAccess.keepConnected]), or stopped. */
    fun connectedInBackground(connected: Boolean) {
        isConnectedInBackground.value = connected
    }

    fun appCameToFront() {
        scope.launch {
            if (!connection.state().syncs) {
                runs.exclusive { disconnection.tellServer() }
                return@launch
            }
            runs.request(SyncRequest(entriesFirst = setOfNotNull(entryResumeContinues())))
        }
    }

    fun appWentToBack() {
        handOff()
    }

    /** A reader or the player recorded a period of reading or watching: on leaving, pausing, or a checkpoint. */
    fun readingRecorded() {
        handOff()
    }

    /** Fetches [entryId]'s changes ahead of everything else, as when it is opened (D052). */
    fun entryOpened(entryId: Long) {
        scope.launch {
            if (!connection.state().syncs) return@launch
            // A run already going fetches it if it can take entries, and otherwise the one asked for here
            handOff.checking(setOf(entryId))
            runs.request(SyncRequest(entriesFirst = setOf(entryId)))
        }
    }

    /**
     * Has the platform's work for a long run at [stage] wait for the network the person allows it: a first download
     * waits for Wi-Fi as they chose for it (D022), a full resync as for changes. Work scheduled before they changed
     * that would go on waiting for the network it was scheduled for.
     */
    private suspend fun keepLongRun(stage: SyncStage) {
        val onMobileData = if (stage.isFirstDownload) preferences.useMobileData else preferences.changesOnMobileData
        var scheduled = false
        onMobileData.changes().distinctUntilChanged().collect { onMetered ->
            if (scheduled) work.dropLongRun()
            work.longRun(onMetered)
            scheduled = true
        }
    }

    private fun handOff() {
        scope.launch { if (connection.state().syncs) work.handOff() }
    }

    private suspend fun tryAgainWhenNotReached() = coroutineScope {
        launch {
            network.switches().collect {
                if (runs.lastOutcome.value == SyncOutcome.UNREACHABLE) runs.request(SyncRequest())
            }
        }
        var backoff = FIRST_RETRY
        runs.ends.filter { it != SyncOutcome.IDLE }.collectLatest { outcome ->
            if (outcome != SyncOutcome.UNREACHABLE && outcome != SyncOutcome.FAILED) {
                backoff = FIRST_RETRY
                return@collectLatest
            }
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(LONGEST_RETRY)
            runs.request(SyncRequest())
        }
    }

    private suspend fun sendLocalEdits(): Nothing = coroutineScope {
        val pacing = RunPacing()
        launch { localChanges.writes().collect { pacing.hear() } }
        pacing.follow { runs.request(SyncRequest(onlyIfChanged = true)) }
    }

    private suspend fun entryResumeContinues(): Long? = handler.await {
        sync_hand_offQueries.lastReadEntry(profileStore.currentProfileId).awaitAsOneOrNull()
    }

    private companion object {
        /** In bytes; what is left of less is sent before a notification of it could be read. */
        const val LONG_SENDING = 50L * 1024 * 1024

        val FIRST_RETRY = 30.seconds
        val LONGEST_RETRY = 15.minutes
    }
}
