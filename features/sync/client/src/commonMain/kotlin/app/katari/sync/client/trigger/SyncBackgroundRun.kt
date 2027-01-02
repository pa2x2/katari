package app.katari.sync.client.trigger

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.work.WorkOutcome
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.localsource.send.LocalSending
import app.katari.sync.client.localsource.send.LocalSendingProgress
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.run.SyncRequest
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.client.status.SyncStatusFlow
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.minutes

/** What a sync run started by the platform's background work does, the same on every platform. */
@Inject
class SyncBackgroundRun(
    private val runs: SyncRuns,
    private val connection: SyncConnection,
    private val statusFlow: SyncStatusFlow,
    private val work: SyncBackgroundWork,
    private val preferences: SyncPreferences,
    private val localTitles: LocalSendingProgress,
    private val network: NetworkConnectivity,
    private val access: SyncBackgroundAccess? = null,
) {
    /**
     * A periodic sync, unless the person turned background sync off or the system restricts background work now;
     * the next period tries again, so it never asks to be retried.
     */
    suspend fun periodic(): WorkOutcome {
        if (!preferences.syncInBackground.get() || access?.allowsBackgroundSync() == false) return WorkOutcome.Done
        val _ = runs.runAndWait(SyncRequest())
        return WorkOutcome.Done
    }

    /**
     * A long run ([app.katari.sync.client.connection.SyncStage.movesLibrary]), to its end, giving [onProgress] the
     * status each time it changes, for the platform to show; retried while the server can't be reached. It waits for
     * the run going now, which may be carrying the library's upload on past the stage that asked for this.
     */
    suspend fun longRun(onProgress: (SyncStatus) -> Unit): WorkOutcome {
        if (!connection.state().stage.movesLibrary && !runs.running.value) return WorkOutcome.Done
        return coroutineScope {
            val reporting = launch { statusFlow.status().collect(onProgress) }
            try {
                runs.runAndWait(SyncRequest()).toWork()
            } finally {
                reporting.cancel()
            }
        }
    }

    /**
     * Waits until the files of local titles are sent, which goes on by itself while the app runs
     * ([app.katari.sync.client.localsource.send.LocalTitleSending]), giving [onProgress] how far it got each time a
     * whole percent or a title was sent; retried once it stood still for a while, as while the server can't be reached.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun sendLocalTitles(onProgress: (LocalSending) -> Unit): WorkOutcome = coroutineScope {
        val reporting = launch {
            // Android drops the notifications of an app that posts one for each of many small files
            localTitles.changes().distinctUntilChangedBy { it.titles to it.percent }.collect(onProgress)
        }
        try {
            localTitles.changes().transformLatest { sending ->
                if (sending.isDone) emit(WorkOutcome.Done)
                delay(STANDS_STILL)
                emit(WorkOutcome.RetryLater)
            }.first()
        } finally {
            reporting.cancel()
        }
    }

    /** Sends what changed; retried while the server can't be reached, until it has it. */
    suspend fun handOff(): WorkOutcome {
        val outcome = runs.runAndWait(SyncRequest(onlyIfChanged = true))
        if (outcome == SyncOutcome.UNREACHABLE && !network.current().countsAsWifi) work.handOffOnWifi()
        return outcome.toWork()
    }

    /** A whole run again, after one left work it couldn't finish; retried until one gets through. */
    suspend fun retry(): WorkOutcome = runs.runAndWait(SyncRequest()).toWork()

    private fun SyncOutcome.toWork(): WorkOutcome = when (this) {
        SyncOutcome.OFFLINE, SyncOutcome.UNREACHABLE, SyncOutcome.FAILED, SyncOutcome.UNFINISHED,
        SyncOutcome.TOKEN_UNREADABLE,
        -> WorkOutcome.RetryLater
        SyncOutcome.SYNCED, SyncOutcome.IDLE, SyncOutcome.WAITING_FOR_WIFI -> WorkOutcome.Done
    }

    private companion object {
        val STANDS_STILL = 5.minutes
    }
}
