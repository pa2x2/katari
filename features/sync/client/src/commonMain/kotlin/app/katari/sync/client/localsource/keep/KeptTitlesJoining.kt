package app.katari.sync.client.localsource.keep

import app.katari.sync.client.kind.localtitle.key
import app.katari.sync.client.localsource.LocalTitleLibrary
import app.katari.sync.client.localsource.request.LocalLibraryRequests
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.data.DatabaseHandler

/**
 * Puts every title of the account in a library here while this device keeps all their files, each title once: one the
 * person takes out again stays out.
 */
@Inject
class KeptTitlesJoining(
    private val handler: DatabaseHandler,
    private val preferences: SyncPreferences,
    private val library: LocalTitleLibrary,
    private val requests: LocalLibraryRequests,
) {
    /** Goes on until cancelled. */
    suspend fun follow() = preferences.localFilesKeptFor.changes().distinctUntilChanged().collectLatest { profile ->
        if (profile.isEmpty()) return@collectLatest
        handler.subscribeToList { sync_local_sourceQueries.titlesToJoin(::LocalTitleId) }.conflate().collect { titles ->
            // Each of these joins where the person chose on the server's page
            val asked = requests.titles()
            titles.filterNot { it in asked }.forEach { title ->
                val key = title.key ?: return@forEach
                // One that couldn't join is tried again with the next change
                if (library.add(key, profile)) {
                    handler.await { sync_local_sourceQueries.noteJoined(title.type, title.folder) }
                }
            }
        }
    }
}
