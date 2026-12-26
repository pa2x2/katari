package app.katari.sync.client.localsource

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.kind.localtitle.LocalFileKind
import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.client.kind.localtitle.LocalTitleKind
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.run.SyncRequest
import app.katari.sync.client.run.SyncRuns
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.core.common.preference.minusAssign
import tachiyomi.core.common.preference.plusAssign
import tachiyomi.data.DatabaseHandler

/** Where the files of a title of the local source are kept, as the person chose. */
data class LocalTitleChoice(
    val title: LocalTitleId,
    /** Whether this device sends its files, by the choice made for the title or else for its type. */
    val isSent: Boolean,
    /** Whether the account keeps the title now, which other devices see it by. */
    val isOnServer: Boolean,
)

/** Changes which titles of the local source this device keeps on the server. */
@Inject
class LocalTitleChoices(
    private val handler: DatabaseHandler,
    private val preferences: SyncPreferences,
    private val writing: SyncWriting,
    private val runs: SyncRuns,
) {
    /**
     * Whether the titles of [type] go to the server by themselves. Turned off, those there already stay: other devices
     * may be reading them.
     */
    fun sendType(type: EntryType, sends: Boolean) {
        if (sends) preferences.localTypesKept -= type.name else preferences.localTypesKept += type.name
    }

    /** Where the title of the entry [entryId] is kept; null for one that never leaves, or isn't in the library. */
    fun placeOf(entryId: Long): Flow<LocalTitleChoice?> = combine(
        handler.subscribeToOneOrNull { sync_local_sourceQueries.titlePlace(entryId) },
        preferences.choicesChanges(),
        preferences.localTypesKept.changes(),
    ) { row, choices, typesKept ->
        if (row == null || !choices.syncs(DataGroup.LOCAL_SOURCE)) return@combine null
        val title = LocalTitleId(row.type, row.folder)
        LocalTitleChoice(title, isSent = row.on_server ?: (title.entryType?.name !in typesKept), isOnServer = row.kept)
    }.distinctUntilChanged()

    /** Sends [title] whatever its type does, and again when it was taken off the server. */
    suspend fun keepOnServer(title: LocalTitleId) {
        handler.await(inTransaction = true) {
            sync_local_sourceQueries.disagreeOnCopies(title.type, title.folder)
            sync_local_sourceQueries.keepOnServer(title.type, title.folder, onServer = true)
        }
    }

    /** Stops sending [title] and takes it off the server, for every device; what lies in their own folders stays. */
    suspend fun keepHere(title: LocalTitleId) {
        writing.write { session ->
            sync_local_sourceQueries.keepOnServer(title.type, title.folder, onServer = false)
            sync_local_sourceQueries.files(title.type, title.folder).awaitAsList().forEach { file ->
                session.delete(LocalFileKind, file.record_key)
            }
            session.delete(LocalTitleKind, LocalTitleKind.key(title))
        }
        runs.request(SyncRequest(onlyIfChanged = true))
    }
}
