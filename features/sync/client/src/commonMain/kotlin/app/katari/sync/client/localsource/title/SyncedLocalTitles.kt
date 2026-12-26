package app.katari.sync.client.localsource.title

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.sync.client.account.DeviceDirectory
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.kind.localtitle.id
import app.katari.sync.client.kind.localtitle.key
import app.katari.sync.client.localsource.download.LocalFileDownloads
import app.katari.sync.client.localsource.download.LocalFileRemoval
import app.katari.sync.client.localsource.keep.LocalTitleKeeping
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import logcat.LogPriority
import okhttp3.OkHttpClient
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.server.DownloadedFile
import tachiyomi.source.local.server.ListedServerTitle
import tachiyomi.source.local.server.LocalTitleKey
import tachiyomi.source.local.server.ServerTitle
import tachiyomi.source.local.server.ServerTitleFile
import tachiyomi.source.local.server.ServerTitles

/** The account's local titles as the local source shows them, from what this device's records say of them. */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class SyncedLocalTitles(
    private val handler: DatabaseHandler,
    private val preferences: SyncPreferences,
    private val connection: SyncConnection,
    private val devices: DeviceDirectory,
    private val pictures: LocalFilePictures,
    private val downloads: LocalFileDownloads,
    private val removal: LocalFileRemoval,
    private val keeping: LocalTitleKeeping,
    private val runs: SyncRuns,
) : ServerTitles {
    /** Whether the account's titles are any of this device's business. */
    private val takesPart: Flow<Boolean> = combine(
        connection.states(),
        preferences.choicesChanges(),
    ) { state, choices -> state.syncs && choices.syncs(DataGroup.LOCAL_SOURCE) }

    override val changes: Flow<Unit> = combine(
        takesPart,
        handler.subscribeToOne { sync_local_sourceQueries.watch() },
        keeping.changes(),
    ) { _, _, _ -> }

    override val reached: Flow<Unit> = runs.ends.filter { it == SyncOutcome.SYNCED }.map {}

    override val client: OkHttpClient get() = pictures.client

    override suspend fun list(): List<ListedServerTitle> {
        if (!takesPart.first()) return emptyList()
        val names = devices.listed()
        val kept = keeping.current()
        return handler.awaitList { sync_local_sourceQueries.placedFiles(::PlacedFile) }
            .groupBy { it.title }
            .mapNotNull { (title, files) ->
                title.key?.let { ListedServerTitle(it, files.map { it.toFile(names) }, kept.by(title)) }
            }
    }

    override suspend fun find(title: LocalTitleKey): ServerTitle? {
        if (!takesPart.first()) return null
        val id = title.id
        val names = devices.listed()
        return handler.await(inTransaction = true) {
            val files = sync_local_sourceQueries.placedFilesOf(id.type, id.folder, ::PlacedFile).awaitAsList()
            if (files.isEmpty()) return@await null
            val row = sync_local_sourceQueries.title(id.type, id.folder).awaitAsOneOrNull()
            val details = sync_local_sourceQueries.file(id.type, id.folder, LocalTitleDetailsFile.NAME)
                .awaitAsOneOrNull()
            ServerTitle(
                files = files.map { it.toFile(names) },
                cover = row?.cover_sha256?.let(pictures::address),
                inside = row?.inside?.let(::readInside),
                details = details?.text,
                // Until the title's own record came, nothing says what the files make up
                lacksFilesOfHere = row?.lacks_files_of_here != false,
            )
        }
    }

    override suspend fun download(title: LocalTitleKey, file: ServerTitleFile, onProgress: (Long) -> Unit) =
        downloads.download(title, file.path, onProgress)

    override suspend fun deleteDownloads(title: LocalTitleKey, paths: Collection<String>) =
        removal.delete(title, paths)

    override suspend fun stopKeeping(title: LocalTitleKey) = keeping.keep(title.id, keeps = false)

    private fun readInside(text: String): LocalTitleDetails? = try {
        LocalTitleDetailsFile.read(text)
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "Can't read what another device found in a title's files" }
        null
    }

    /** A row of what the server has of a title and what is known of it here, as both queries of them give it. */
    private inner class PlacedFile(
        type: String,
        folder: String,
        private val path: String,
        private val sha256: String,
        private val size: Long,
        private val modifiedAt: Long,
        private val isPictureFolder: Boolean,
        private val inside: String?,
        private val sender: Long?,
        private val heardAt: Long,
        private val downloadedSize: Long?,
        private val downloadedAt: Long?,
        private val differsHere: Long,
    ) {
        val title = LocalTitleId(type, folder)

        fun toFile(deviceNames: Map<DeviceId, String>) = ServerTitleFile(
            path = path,
            isPictureFolder = isPictureFolder,
            size = size,
            modifiedAt = modifiedAt,
            heardAt = heardAt,
            insideText = inside,
            address = pictures.address(sha256),
            sender = sender?.let { deviceNames[DeviceId(it)].orEmpty() },
            download = if (downloadedSize != null && downloadedAt != null) {
                DownloadedFile(downloadedSize, downloadedAt)
            } else {
                null
            },
            differsHere = differsHere == 1L,
        )
    }
}
