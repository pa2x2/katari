package app.katari.sync.client.localsource

import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.client.part.enumsNamed
import app.katari.sync.client.preference.SyncPreferences
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.data.DatabaseHandler
import app.katari.sync.data.LibraryTitles as TitleRow

/** A title of the local source in a library that syncs here. */
data class LocalLibraryTitle(
    val id: LocalTitleId,
    /** Whether this device sends its files, by the choice made for the title or else for its type. */
    val isSent: Boolean,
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
        preferences.localTypesKept.changes(),
    ) { rows, _, _ -> titlesIn(rows) }.distinctUntilChanged()

    private fun titlesIn(rows: List<TitleRow>): List<LocalLibraryTitle> {
        val choices = preferences.choices()
        val typesKept = preferences.localTypesKept.get().enumsNamed(EntryType.entries)
        return rows.filter { choices.syncsProfile(it.profile_uuid) }
            .map { row ->
                val id = LocalTitleId(row.type, row.folder)
                LocalLibraryTitle(id, isSent = row.on_server ?: (id.entryType !in typesKept), checkAt = row.check_at)
            }
            .distinct()
    }
}
