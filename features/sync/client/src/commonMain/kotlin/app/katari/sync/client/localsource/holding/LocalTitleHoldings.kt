package app.katari.sync.client.localsource.holding

import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.connection.SyncConnection
import app.katari.sync.client.kind.localtitle.LocalHoldingKind
import app.katari.sync.client.localsource.LocalLibraryTitles
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.part.DeviceChoices
import app.katari.sync.client.run.SyncRequest
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.data.FilesHeld
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.device.LinkedDevice
import app.katari.sync.records.localtitle.HeldFiles
import app.katari.sync.records.localtitle.HeldTitle
import app.katari.sync.records.localtitle.LocalHoldingPayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.records.payload.Stamped
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import tachiyomi.data.DatabaseHandler
import kotlin.time.Duration.Companion.seconds
import app.katari.sync.data.Sync_local_source_holdings as HoldingRow

/** What [device] has of a title of the local source; this device where it is null. */
data class LocalTitleHolding(
    val device: LinkedDevice?,
    val held: HeldTitle,
    /** Whether it takes the account's titles. One that did before keeps the files it said it has, whatever becomes of them. */
    val takesTitles: Boolean = true,
)

/** What each device of the account has of its local titles, which this one tells the others of itself. */
@Inject
class LocalTitleHoldings(
    private val handler: DatabaseHandler,
    private val libraryTitles: LocalLibraryTitles,
    private val choices: DeviceChoices,
    private val connection: SyncConnection,
    private val writing: SyncWriting,
    private val runs: SyncRuns,
) {
    /** The devices that have something of [title], this one first. */
    fun of(title: LocalTitleId): Flow<List<LocalTitleHolding>> = combine(
        heldHere().map { it[title] }.distinctUntilChanged(),
        handler.subscribeToList { sync_local_sourceQueries.holdings(title.type, title.folder) },
        choices.others(),
    ) { here, rows, others ->
        val told = rows.associate { DeviceId(it.device) to it.held() }
        listOfNotNull(here?.let { LocalTitleHolding(null, it) }) +
            others.filterNot { it.device.backupsOnly }.mapNotNull { other ->
                val takesTitles = other.choices?.syncs(DataGroup.LOCAL_SOURCE) == true
                told[other.device.id]?.let { LocalTitleHolding(other.device, it, takesTitles) }
            }
    }.distinctUntilChanged()

    /** Tells the account what this device has whenever that changed. Goes on until cancelled. */
    suspend fun follow() {
        val device = connection.state().device ?: return
        combine(heldHere(), toldBy(device)) { held, told -> held != told }.filter { it }.conflate().collect {
            // Every file that is downloaded or found counts as a change
            delay(SETTLES)
            tell(device)
        }
    }

    /** Tells the account now what this device, which is [device] there, has. */
    suspend fun tell(device: DeviceId) {
        val held = heldHere().first()
        val told = toldBy(device).first()
        val changed = held.filter { (title, now) -> told[title] != now }
        val gone = told.keys - held.keys
        if (changed.isEmpty() && gone.isEmpty()) return
        (changed.keys + gone).chunked(BATCH).forEach { batch ->
            writing.write { session ->
                batch.forEach { title ->
                    val key = LocalTitleRecords.holdingKey(title, device)
                    val now = changed[title]
                    if (now == null) {
                        session.delete(LocalHoldingKind, key)
                    } else {
                        val stamped = Stamped(now, session.newEdit())
                        val payload = LocalHoldingPayload(title.type, title.folder, device, stamped)
                        session.change(LocalHoldingKind, key, payload)
                    }
                }
            }
        }
        runs.request(SyncRequest(onlyIfChanged = true))
    }

    private fun toldBy(device: DeviceId): Flow<Map<LocalTitleId, HeldTitle>> =
        handler.subscribeToList { sync_local_sourceQueries.holdingsOfDevice(device.value) }
            .map { rows -> rows.associate { LocalTitleId(it.type, it.folder) to it.held() } }

    /** Of the titles the account keeps, those this device has anything of. */
    private fun heldHere(): Flow<Map<LocalTitleId, HeldTitle>> = combine(
        handler.subscribeToList { sync_local_sourceQueries.titles(::LocalTitleId) },
        handler.subscribeToList { sync_local_sourceQueries.filesHeld() },
        libraryTitles.changes(),
    ) { titles, files, library ->
        val inLibrary = library.mapTo(HashSet()) { it.id }
        val filesOf = files.groupBy { LocalTitleId(it.type, it.folder) }
        titles.associateWith { title ->
            val held = filesOf[title].orEmpty()
            HeldTitle(
                inLibrary = title in inLibrary,
                own = held.files(downloaded = false),
                downloaded = held.files(downloaded = true),
            )
        }.filterValues { !it.isNothing }
    }.distinctUntilChanged()

    private fun List<FilesHeld>.files(downloaded: Boolean): HeldFiles =
        find { it.downloaded == downloaded }?.let { HeldFiles(it.files.toInt(), it.bytes) } ?: HeldFiles()

    private fun HoldingRow.held() = HeldTitle(
        inLibrary = in_library,
        own = HeldFiles(own_files.toInt(), own_bytes),
        downloaded = HeldFiles(downloaded_files.toInt(), downloaded_bytes),
    )

    private companion object {
        val SETTLES = 10.seconds

        // Few enough that nothing else waits long for the database
        const val BATCH = 50
    }
}
