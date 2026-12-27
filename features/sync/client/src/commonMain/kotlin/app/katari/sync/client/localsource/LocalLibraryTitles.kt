package app.katari.sync.client.localsource

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import app.katari.sync.data.LibraryTitles as TitleRow

/** A title of the local source in a library that syncs here. */
data class LocalLibraryTitle(
    val id: LocalTitleId,
    /** Whether this device sends its files, by the choice made for the title or else for its type. */
    val isSent: Boolean,
    /** Whether nothing was chosen for the title alone, so that its type decides. */
    val followsType: Boolean,
    /** Epoch milliseconds when its folder is next compared with the server; 0 for now. */
    val checkAt: Long,
)

/** The titles of the local source this device keeps on the server: those in its libraries. */
@Inject
class LocalLibraryTitles(private val handler: DatabaseHandler, private val preferences: SyncPreferences) {
    suspend fun all(): List<LocalLibraryTitle> = titlesIn(
        handler.awaitList {
            sync_local_sourceQueries.libraryTitles()
        },
    )

    fun changes(): Flow<List<LocalLibraryTitle>> = combine(
        handler.subscribeToList { sync_local_sourceQueries.libraryTitles() },
        preferences.choicesChanges(),
        preferences.localTypesSentChanges(),
    ) { rows, _, _ -> titlesIn(rows) }.distinctUntilChanged()

    /**
     * Whether [title] is still to be sent, for the transaction that records what its folder holds: the person can take
     * it off the server while that is being read.
     */
    internal suspend fun isStillSent(database: Database, title: LocalTitleId): Boolean =
        database.sync_local_sourceQueries.choiceOf(title.type, title.folder).awaitAsOneOrNull()?.on_server
            ?: (title.entryType in preferences.localTypesSent())

    private fun titlesIn(rows: List<TitleRow>): List<LocalLibraryTitle> {
        val choices = preferences.choices()
        val typesSent = preferences.localTypesSent()
        return rows.filter { choices.syncsProfile(it.profile_uuid) }
            .map { row ->
                val id = LocalTitleId(row.type, row.folder)
                LocalLibraryTitle(
                    id = id,
                    isSent = row.on_server ?: (id.entryType in typesSent),
                    followsType = row.on_server == null,
                    checkAt = row.check_at,
                )
            }
            .distinct()
    }
}
