package app.katari.sync.client.localsource.request

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.sync.client.apply.Resolved
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.kind.localtitle.LocalLibraryRequestKind
import app.katari.sync.client.kind.localtitle.key
import app.katari.sync.client.localsource.LocalTitleLibrary
import app.katari.sync.client.localsource.holding.LocalTitleHoldings
import app.katari.sync.client.localsource.workOn
import app.katari.sync.client.run.SyncRequest
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.LibraryRequest
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.payload.Stamped
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler

/** Puts titles in the library of this device, and takes them out of it, as the person asked on the server's page. */
@Inject
class LocalLibraryRequests(
    private val handler: DatabaseHandler,
    private val connection: SyncConnection,
    private val library: LocalTitleLibrary,
    private val holdings: LocalTitleHoldings,
    private val writing: SyncWriting,
    private val runs: SyncRuns,
) {
    /** Goes on until cancelled. */
    suspend fun follow() {
        val device = connection.state().device ?: return
        workOn(waitingFor(device)) {
            waitingFor(device).first().map { carryOut(it, device) }.all { it }
        }
    }

    /** The titles this device was asked about and hasn't answered for yet. */
    internal suspend fun titles(): Set<LocalTitleId> {
        val device = connection.state().device ?: return emptySet()
        return handler.await { libraryRequests() }.filter { it.device == device }.mapTo(HashSet()) { it.title }
    }

    /** The requests to [device] about titles that are known here. */
    private fun waitingFor(device: DeviceId) = combine(
        handler.subscribeToList { sync_recordsQueries.byKind(LocalLibraryRequestKind.name) },
        handler.subscribeToList { sync_local_sourceQueries.titles(::LocalTitleId) },
    ) { _, titles ->
        handler.await { libraryRequests() }.filter { it.device == device && it.title in titles }
    }.distinctUntilChanged()

    /** Returns false where it is to be tried again. */
    private suspend fun carryOut(waiting: StoredLibraryRequest, device: DeviceId): Boolean {
        // A title of a type only a later version has waits for that version
        val title = waiting.title.key ?: return true
        val request = waiting.request.value
        // This device doesn't take it in by itself any more: it is where the person wants it, or stays out
        handler.await { sync_local_sourceQueries.noteJoined(waiting.title.type, waiting.title.folder) }
        val done = if (request.inLibrary) {
            library.add(title, request.profileUuid, categoryOf(request))
        } else {
            library.remove(title)
        }
        if (!done) return false
        // First, so nobody sees the title neither asked for nor there
        holdings.tell(device)
        writing.write { session ->
            // One made on the page meanwhile is still to be done
            if (waiting in libraryRequests()) session.delete(LocalLibraryRequestKind, waiting.key)
        }
        runs.request(SyncRequest(onlyIfChanged = true))
        return true
    }

    /** The category it is to join in; null where that isn't here, or none was chosen. */
    private suspend fun categoryOf(request: LibraryRequest): Long? {
        if (request.categoryKey.isEmpty()) return null
        val category = writing.write { it.categoryId(request.categoryKey, request.profileUuid) }
        return (category as? Resolved.Found)?.id
    }
}

/** A request as this device has it from the account. */
internal data class StoredLibraryRequest(
    val key: String,
    val title: LocalTitleId,
    val device: DeviceId,
    val request: Stamped<LibraryRequest>,
)

/** What the server's page asked of the account's devices that they haven't done yet. */
internal suspend fun Database.libraryRequests(): List<StoredLibraryRequest> =
    sync_recordsQueries.byKind(LocalLibraryRequestKind.name).awaitAsList()
        .filter { !it.deleted && LocalLibraryRequestKind.reads(it.kind_version.toInt()) }
        .map { stored ->
            val payload = LocalLibraryRequestKind.decode(stored.payload)
            val title = LocalTitleId(payload.type, payload.folder)
            StoredLibraryRequest(stored.record_key, title, payload.device, payload.request)
        }
