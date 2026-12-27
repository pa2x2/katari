package app.katari.sync.client.localsource

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplySession
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.kind.localtitle.LocalFileKind
import app.katari.sync.client.kind.localtitle.LocalHoldingKind
import app.katari.sync.client.kind.localtitle.LocalLibraryRequestKind
import app.katari.sync.client.kind.localtitle.LocalTitleKind
import app.katari.sync.client.localsource.holding.LocalTitleHolding
import app.katari.sync.client.localsource.holding.LocalTitleHoldings
import app.katari.sync.client.localsource.request.libraryRequests
import app.katari.sync.client.run.SyncRequest
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.HeldFiles
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.data.DatabaseHandler

/** What goes from where as a title is deleted from the server. */
data class LocalTitleLoss(
    val onServer: HeldFiles,
    /** The devices that have something of it, this one first. */
    val devices: List<LocalTitleHolding>,
)

/** Deletes titles of the local source from the server, and with that from every device that syncs them. */
@Inject
class LocalTitleDeletion(
    private val handler: DatabaseHandler,
    private val holdings: LocalTitleHoldings,
    private val writing: SyncWriting,
    private val runs: SyncRuns,
) {
    fun lossOf(title: LocalTitleId): Flow<LocalTitleLoss> = combine(
        handler.subscribeToOne { sync_local_sourceQueries.serverSizeOf(title.type, title.folder) },
        holdings.of(title),
    ) { server, devices -> LocalTitleLoss(HeldFiles(server.files.toInt(), server.bytes ?: 0), devices) }
        .distinctUntilChanged()

    /**
     * Deletes [title] from the server, and what was downloaded of it on every device. With [ownFilesToo], the files the
     * person put on their devices go as well, this one's included.
     */
    suspend fun delete(title: LocalTitleId, ownFilesToo: Boolean) {
        writing.write { session ->
            sync_local_sourceQueries.letDownloadsGo(title.type, title.folder)
            if (ownFilesToo) {
                sync_local_sourceQueries.letOwnGo(title.type, title.folder)
                val devices = sync_local_sourceQueries.holdings(title.type, title.folder).awaitAsList()
                    .filter { it.own_files > 0 }
                    .map { DeviceId(it.device) }
                val key = LocalTitleRecords.titleKey(title)
                sync_recordsQueries.getByKey(key).awaitAsOneOrNull()?.takeUnless { it.deleted }?.let { stored ->
                    val payload = LocalTitleKind.decode(stored.payload).copy(deletesOwnFilesOn = devices)
                    session.change(LocalTitleKind, key, payload)
                }
            }
            session.deleteLocalTitle(title)
        }
        runs.request(SyncRequest(onlyIfChanged = true))
    }
}

/** Deletes everything the account has of [title]. */
internal suspend fun ApplySession.deleteLocalTitle(title: LocalTitleId) {
    val queries = database.sync_local_sourceQueries
    queries.files(title.type, title.folder).awaitAsList().forEach { delete(LocalFileKind, it.record_key) }
    queries.holdings(title.type, title.folder).awaitAsList().forEach { delete(LocalHoldingKind, it.record_key) }
    database.libraryRequests().filter { it.title == title }.forEach { delete(LocalLibraryRequestKind, it.key) }
    delete(LocalTitleKind, LocalTitleRecords.titleKey(title))
}
