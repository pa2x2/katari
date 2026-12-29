package app.katari.sync.client.run

import app.katari.sync.client.account.DeviceDirectory
import app.katari.sync.client.apply.IncomingRecords
import app.katari.sync.client.connection.DeviceNaming
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.connection.SyncStage
import app.katari.sync.client.handoff.EntryHandOff
import app.katari.sync.client.kind.SyncKinds
import app.katari.sync.client.server.Refusal
import app.katari.sync.client.server.SyncFailure
import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.pull.PullPage
import app.katari.sync.protocol.pull.PullRequest
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Pulls every page after the device's position, oldest first. Each page is applied together with the position it
 * moves the device to ([IncomingRecords.apply]), so a pull cut off anywhere resumes after the last page applied and
 * never applies one twice or half of one.
 *
 * While a page is applied, the next one is already asked for, so the network and the database take turns less: a
 * library's first download spends about as long on each. The request says how far the device has applied
 * ([PullRequest.syncedUpTo]), so the server holds back the deletion markers of a page the app stops before applying. A
 * server that predates that would take the request's position as applied, so from it each page is asked for only
 * once the one before is applied.
 *
 * Before applying, each page is checked against the server the position belongs to (D048): a page from another
 * server ([ServerContinuity]), or a refusal of the position as unknown, means the server was lost or restored, and one
 * refused as expired means it no longer keeps the deletions since; either way it throws [ResyncNeeded] and applies
 * nothing.
 */
@Inject
class PullChanges(
    private val connection: SyncConnection,
    private val continuity: ServerContinuity,
    private val incoming: IncomingRecords,
    private val handOff: EntryHandOff,
    private val naming: DeviceNaming,
    private val devices: DeviceDirectory,
) {
    /** [onPage] hears where each page applied moved the device, and the account's sequence then. */
    suspend fun pullAll(
        client: SyncServerClient,
        device: DeviceId,
        liveOnly: Boolean,
        onPage: (position: Long, accountSequence: Long) -> Unit = { _, _ -> },
    ): Unit = coroutineScope {
        val state = connection.state()
        val pages = Pages(
            client = client,
            // Each pull says how this device presents itself, so its row in the device list follows app updates
            request = PullRequest(
                liveOnly = liveOnly,
                device = naming.description(),
                resync = state.stage == SyncStage.RESYNC,
            ),
        )
        var next = pages.fetch(this, after = state.position, afterChain = state.chain)
        var applied = state.position
        while (true) {
            val page = next.await().getOrThrow()
            continuity.check(page.server)
            val early = page.hasMore && page.keepsSyncedUpTo
            if (early) {
                next =
                    pages.fetch(this, after = page.nextCursor, afterChain = page.nextChain, syncedUpTo = applied)
            }
            if (state.stage == SyncStage.DOWNLOADING && page.handsOutKinds && page.hasMore && applied == 0L) {
                takeLibrary(client)
            }
            // Before applying, so the records name their devices as soon as they show
            devices.learn(page.records, device, client)
            val _ = handOff.watching(client, device, page.records) { val _ = incoming.apply(page) }
            applied = page.nextCursor
            onPage(page.nextCursor, page.server.sequence)
            if (!page.hasMore) return@coroutineScope
            if (!early) next = pages.fetch(this, after = page.nextCursor, afterChain = page.nextChain)
        }
    }

    /**
     * Takes the account's titles and their categories ahead of the rest of a first download, which goes through every
     * chapter in the order they were last changed: minutes in which the library would fill one title at a time.
     */
    private suspend fun takeLibrary(client: SyncServerClient) {
        var after = 0L
        do {
            val page = client.kinds(SyncKinds.library, after)
            incoming.applyAhead(page.records)
            after = page.records.lastOrNull()?.sequence ?: after
        } while (page.hasMore)
    }

    private class Pages(private val client: SyncServerClient, private val request: PullRequest) {
        /** A failure waits in the result rather than cancelling [scope], so a page being applied meanwhile commits. */
        fun fetch(
            scope: CoroutineScope,
            after: Long,
            afterChain: String,
            syncedUpTo: Long? = null,
        ): Deferred<Result<PullPage>> {
            val pageRequest = request.copy(after = after, afterChain = afterChain, syncedUpTo = syncedUpTo)
            return scope.async { runCatching { pull(pageRequest) } }
        }

        private suspend fun pull(request: PullRequest): PullPage = try {
            client.pull(request)
        } catch (e: SyncFailure.Refused) {
            throw when (e.reason) {
                Refusal.PositionUnknown -> ResyncNeeded(SyncStage.RESYNC, server = null)
                Refusal.PositionExpired -> ResyncNeeded(SyncStage.RESYNC_WITHOUT_DELETIONS, server = null)
                else -> e
            }
        }
    }
}
