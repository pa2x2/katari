package app.katari.sync.client.localsource

import app.katari.localtitle.LocalTitleKey
import app.katari.sync.client.kind.localtitle.key
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.server.LocalTitlePlaces
import tachiyomi.source.local.title.LocalTitleFolders
import kotlin.time.Clock

/** How many titles of the local source, and how much their files take. */
data class LocalTitlesSize(
    val titles: Int,
    /** Null until all of them were looked at. */
    val bytes: Long?,
)

/** What is here of the server's files that the person didn't put on this device themselves. */
data class LocalDownloadsSize(
    val files: Int,
    val bytes: Long,
    /** How many of them there are, here or not. */
    val ofFiles: Int,
    /** How many of [files] can go: those of titles that don't keep theirs here. */
    val removableFiles: Int,
    val removableBytes: Long,
)

/** How much the local source's titles take, on the server and in the folders here. */
@Inject
class LocalTitleSizes(
    private val handler: DatabaseHandler,
    private val titles: LocalLibraryTitles,
    private val folders: Lazy<LocalTitleFolders>,
    private val places: LocalTitlePlaces,
) {
    fun onServer(): Flow<LocalTitlesSize> = handler.subscribeToOne { sync_local_sourceQueries.serverSize() }
        .map { LocalTitlesSize(it.titles.toInt(), it.bytes) }
        .distinctUntilChanged()

    fun downloaded(): Flow<LocalDownloadsSize> = places.changes.map { titles ->
        val downloads = titles.values.associateWith { it.downloads() }
        val removable = downloads.filterKeys { it.keptBy == null }.values.flatten()
        LocalDownloadsSize(
            files = downloads.values.sumOf { it.size },
            bytes = downloads.values.sumOf { files -> files.sumOf { it.size } },
            ofFiles = downloads.entries.sumOf { (place, files) -> files.size + place.missing().size },
            removableFiles = removable.size,
            removableBytes = removable.sumOf { it.size },
        )
    }.distinctUntilChanged()

    /**
     * Of the titles in the libraries here that the person put on this device, whether or not they are sent, as the
     * folders are read that sending didn't just look at. What was downloaded doesn't count.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun byType(): Flow<Map<EntryType, LocalTitlesSize>> = combine(titles.changes(), places.changes) { titles, _ ->
        titles.map { it.id }.distinct()
            .filter { id -> id.key?.let(places::hasOwnFiles) == true }
            .groupBy { it.entryType }
    }
        .distinctUntilChanged()
        .transformLatest { byType ->
            val sizes = EntryType.entries.associateWithTo(LinkedHashMap()) { type ->
                LocalTitlesSize(byType[type].orEmpty().size, bytes = null)
            }
            emit(sizes.toMap())
            val known = handler.awaitList {
                sync_local_sourceQueries.ownSizes(Clock.System.now().toEpochMilliseconds())
            }.associate { LocalTitleId(it.type, it.folder) to it.bytes }
            EntryType.entries.forEach { type ->
                val bytes = byType[type].orEmpty().sumOf { known[it] ?: readSize(type, it.folder) }
                sizes[type] = sizes.getValue(type).copy(bytes = bytes)
                emit(sizes.toMap())
            }
        }

    private suspend fun readSize(type: EntryType, folder: String): Long = try {
        val downloaded = places.titles[LocalTitleKey(type, folder)]?.downloads().orEmpty().mapTo(HashSet()) { it.path }
        folders.value.readFolder(type, folder)?.files.orEmpty().filter { it.path !in downloaded }.sumOf { it.size }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "Can't read the folder of a local title" }
        0
    }
}
