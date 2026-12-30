package app.katari.sync.client.localsource.send

import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.file.transfer.FileTransferRule
import app.katari.sync.client.localsource.LocalLibraryTitle
import app.katari.sync.client.localsource.LocalLibraryTitles
import app.katari.sync.client.localsource.check.LocalTitleCheck
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.run.SyncRequest
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.client.server.SyncFailure
import app.katari.sync.client.trigger.RunPacing
import app.katari.sync.data.UnsentTitles
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps the titles this device sends on the server: finds what is new or changed in their folders ([LocalTitleCheck])
 * and sends those files ([LocalTitleUploads]), the two going on beside each other. It runs apart from sync runs, which
 * push the records it makes: a file can take hours, and a run that waited for it would hold up everything else.
 */
@Inject
@SingleIn(AppScope::class)
class LocalTitleSending(
    private val handler: DatabaseHandler,
    private val titles: LocalLibraryTitles,
    private val check: LocalTitleCheck,
    private val uploads: LocalTitleUploads,
    private val connection: SyncConnection,
    private val rule: FileTransferRule,
    private val runs: SyncRuns,
    private val progress: LocalSendingProgress,
) {
    /** Goes on until cancelled, which leaves nothing half done: a file goes on from where it got to. */
    suspend fun follow() = coroutineScope {
        val pacing = RunPacing()
        launch { pacing.follow { runs.request(SyncRequest(onlyIfChanged = true)) } }
        launch { checkFolders(pacing::hear) }
        sendFiles(pacing::hear)
    }

    private suspend fun checkFolders(onRecorded: () -> Unit) = coroutineScope {
        val news = Channel<Unit>(Channel.CONFLATED)
        launch { titles.changes().collect { news.trySend(Unit) } }
        while (true) {
            val next = titles.all().filter { it.isSent }.minByOrNull { it.checkAt }
            val wait = next?.let { (it.checkAt - now()).milliseconds } ?: Duration.INFINITE
            if (next == null || wait.isPositive()) {
                withTimeoutOrNull(wait) { news.receive() }
            } else {
                check(next, onRecorded)
            }
        }
    }

    private suspend fun check(title: LocalLibraryTitle, onRecorded: () -> Unit) {
        val id = title.id
        val device = connection.state().device ?: return
        // A chapter added while the folder is read asks for another look, which the end of this one must not put off
        val began = now()
        handler.await { sync_local_sourceQueries.checkAt(id.type, id.folder, began) }
        val again = try {
            check.check(id, device, onRecorded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Checking a local title failed" }
            LocalTitleCheck.LATER
        }
        handler.await {
            sync_local_sourceQueries.checkedAt(
                at = now() + again.inWholeMilliseconds,
                type = id.type,
                folder = id.folder,
                claimed = began,
            )
        }
    }

    private suspend fun sendFiles(onSent: () -> Unit) = coroutineScope {
        val news = Channel<Unit>(Channel.CONFLATED)
        launch {
            merge(handler.subscribeToList { sync_local_sourceQueries.unsentTitles() }, titles.changes())
                .collect { news.trySend(Unit) }
        }
        val synced = Channel<Unit>(Channel.CONFLATED)
        launch {
            runs.ends.filter { it == SyncOutcome.SYNCED }.collect {
                synced.trySend(Unit)
                news.trySend(Unit)
            }
        }
        // What a title was left with that couldn't go, and when to try that again
        val left = HashMap<UnsentTitles, Long>()
        var backoff = FIRST_BACKOFF
        while (true) {
            rule.allowsLocalTitles().first { it }
            val unsent = unsentTitles()
            if (unsent.isEmpty()) progress.finished()
            left.keys.retainAll(unsent.toSet())
            val next = unsent.filter { (left[it] ?: 0) <= now() }.minByOrNull { left[it] ?: 0 }
            if (next == null) {
                val wait = left.values.minOrNull()?.let { (it - now()).milliseconds } ?: Duration.INFINITE
                withTimeoutOrNull(wait) { news.receive() }
                if (synced.tryReceive().isSuccess) left.keys.removeAll(fittingNow())
                continue
            }
            try {
                val title = LocalTitleId(next.type, next.folder)
                val tried = uploads.send(title, onSent)
                if (tried != null && tried.containsAll(uploads.unsent(title))) {
                    unsentTitles().find { it.type == next.type && it.folder == next.folder }
                        ?.let { left[it] = now() + TRY_AGAIN.inWholeMilliseconds }
                }
                backoff = FIRST_BACKOFF
            } catch (e: SyncFailure) {
                logcat(LogPriority.INFO, e) { "Sending local titles waits for the server" }
                // A run finds out why, where the server refused the device
                if (e is SyncFailure.Refused) runs.request()
                // It may be about this title alone, so the others go first when the server is tried again
                if (e !is SyncFailure.Unreachable) left[next] = now()
                withTimeoutOrNull(backoff) { runs.ends.first { it == SyncOutcome.SYNCED } }
                backoff = minOf(backoff * 2, LONGEST_BACKOFF)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Can't read the files of a local title" }
                left[next] = now() + TRY_AGAIN.inWholeMilliseconds
            }
        }
    }

    /**
     * The titles there is room for by now. Someone told their storage is full deletes something or asks for more, then
     * syncs to see the rest go.
     */
    private suspend fun fittingNow(): Set<UnsentTitles> = try {
        val fitting = uploads.fittingNow()
        unsentTitles().filterTo(HashSet()) { LocalTitleId(it.type, it.folder) in fitting }
    } catch (e: SyncFailure) {
        logcat(LogPriority.INFO, e) { "How much room the server has isn't known" }
        emptySet()
    }

    private suspend fun unsentTitles(): List<UnsentTitles> {
        val sent = titles.all().filter { it.isSent }.mapTo(HashSet()) { it.id }
        return handler.awaitList { sync_local_sourceQueries.unsentTitles() }
            .filter { LocalTitleId(it.type, it.folder) in sent }
    }

    private fun now() = Clock.System.now().toEpochMilliseconds()

    private companion object {
        val TRY_AGAIN = 1.hours
        val FIRST_BACKOFF = 30.seconds
        val LONGEST_BACKOFF = 15.minutes
    }
}
