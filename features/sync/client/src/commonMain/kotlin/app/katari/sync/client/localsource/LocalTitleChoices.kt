package app.katari.sync.client.localsource

import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.kind.localtitle.key
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.run.SyncRequest
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.core.common.preference.minusAssign
import tachiyomi.core.common.preference.plusAssign
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.server.LocalTitlePlaces

/** Where the files of a title of the local source are kept, as the person chose. */
data class LocalTitleChoice(
    val title: LocalTitleId,
    /** Whether this device sends its files, by the choice made for the title or else for its type. */
    val isSent: Boolean,
    /** Whether the account keeps the title now, which other devices see it by. */
    val isOnServer: Boolean,
    /** How many of the files the server has aren't on this device, or are others here. */
    val filesNotHere: Int,
)

/** What the server has of a type's titles that the person put on this device. */
data class LocalTypeOnServer(
    val titles: Int,
    /** Those that go once the type is taken off: nothing was chosen for them alone. */
    val following: Set<LocalTitleId>,
    /** How many of the files the server has of [following] aren't on this device, or are others here. */
    val filesNotHere: Int,
)

/** Changes which titles of the local source this device keeps on the server. */
@Inject
class LocalTitleChoices(
    private val handler: DatabaseHandler,
    private val preferences: SyncPreferences,
    private val titles: LocalLibraryTitles,
    private val places: LocalTitlePlaces,
    private val writing: SyncWriting,
    private val runs: SyncRuns,
) {
    /** Lets the titles of [type] go to the server by themselves, those taken off it with [takeTypeOff] too. */
    fun sendType(type: EntryType) {
        preferences.localTypesKept -= type.name
    }

    /** Stops sending the titles of [type]. Those on the server stay there: other devices may be reading them. */
    fun stopSendingType(type: EntryType) {
        preferences.localTypesKept += type.name
    }

    /** What the server has of the titles this device sends, or sent, by their type. */
    fun onServerByType(): Flow<Map<EntryType, LocalTypeOnServer>> = combine(
        titles.changes(),
        places.changes,
        handler.subscribeToList { sync_local_sourceQueries.filesNotHere() },
    ) { titles, onServer, notHere ->
        val filesNotHere = notHere.associate { LocalTitleId(it.type, it.folder) to it.files.toInt() }
        titles.distinctBy { it.id }
            .filter { title -> title.id.key?.let(onServer::get)?.hasOwnFiles == true }
            .groupBy { it.id.entryType }
            .mapNotNull { (type, ofType) ->
                val following = ofType.filter { it.followsType }.mapTo(LinkedHashSet()) { it.id }
                type?.let { it to LocalTypeOnServer(ofType.size, following, following.sumOf { filesNotHere[it] ?: 0 }) }
            }
            .toMap()
    }.distinctUntilChanged()

    /**
     * Stops sending the titles of [type] and takes off the server, for every device, those nothing was chosen for alone.
     * What is here of them stays.
     */
    suspend fun takeTypeOff(type: EntryType) {
        stopSendingType(type)
        val onServer = handler.awaitList { sync_local_sourceQueries.titles(::LocalTitleId) }.toSet()
        val following = titles.all().filter { it.followsType && it.id.entryType == type }
            .mapTo(LinkedHashSet()) { it.id }
            .filter { title -> title in onServer && title.key?.let(places::hasOwnFiles) == true }
        // Each by itself, so that other writes needn't wait for all of them
        for (title in following) {
            val isTakenOff = writing.write { session ->
                // Turned on again meanwhile
                if (type in preferences.localTypesSent()) return@write false
                session.deleteLocalTitle(title)
                sync_local_sourceQueries.disagreeOnCopies(title.type, title.folder)
                sync_local_sourceQueries.followType(title.type, title.folder)
                true
            }
            if (!isTakenOff) break
        }
        runs.request(SyncRequest(onlyIfChanged = true))
    }

    /** Where the title of the entry [entryId] is kept; null for one that never leaves, or isn't in the library. */
    fun placeOf(entryId: Long): Flow<LocalTitleChoice?> = combine(
        handler.subscribeToOneOrNull { sync_local_sourceQueries.titlePlace(entryId) },
        preferences.choicesChanges(),
        preferences.localTypesSentChanges(),
    ) { row, choices, typesSent ->
        if (row == null || !choices.syncs(DataGroup.LOCAL_SOURCE)) return@combine null
        val title = LocalTitleId(row.type, row.folder)
        LocalTitleChoice(
            title,
            isSent = row.on_server ?: (title.entryType in typesSent),
            isOnServer = row.kept,
            filesNotHere = row.not_here.toInt(),
        )
    }.distinctUntilChanged()

    /** Sends [title] whatever its type does, and again when it was taken off the server. */
    suspend fun keepOnServer(title: LocalTitleId) {
        handler.await(inTransaction = true) {
            sync_local_sourceQueries.disagreeOnCopies(title.type, title.folder)
            sync_local_sourceQueries.keepOnServer(title.type, title.folder, onServer = true)
        }
    }

    /** Stops sending [title] and takes it off the server, for every device; what is here of it stays. */
    suspend fun keepHere(title: LocalTitleId) {
        writing.write { session ->
            sync_local_sourceQueries.keepOnServer(title.type, title.folder, onServer = false)
            session.deleteLocalTitle(title)
        }
        runs.request(SyncRequest(onlyIfChanged = true))
    }
}
