package app.katari.sync.client.localsource.keep

import app.katari.profiles.core.ProfileDatabase
import app.katari.profiles.core.ProfileStore
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.records.localtitle.LocalTitleId
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import tachiyomi.data.DatabaseHandler
import tachiyomi.source.local.server.KeptBy

/** Which titles of the local source keep all their files on this device. */
data class KeptLocalTitles(
    /** Whether every title does, whatever [titles] says. */
    val everything: Boolean,
    /** Those the person chose it for. */
    val titles: Set<LocalTitleId>,
) {
    /** Null while [title] has only the files here that were asked for. */
    fun by(title: LocalTitleId): KeptBy? = when {
        everything -> KeptBy.DEVICE
        title in titles -> KeptBy.TITLE
        else -> null
    }
}

/** Changes which titles of the local source keep all their files on this device. */
@Inject
class LocalTitleKeeping(
    private val handler: DatabaseHandler,
    private val preferences: SyncPreferences,
    private val profileStore: ProfileStore,
    private val profiles: ProfileDatabase,
    private val runs: SyncRuns,
) {
    fun changes(): Flow<KeptLocalTitles> = combine(
        preferences.localFilesKeptFor.changes(),
        handler.subscribeToList { sync_local_sourceQueries.titlesKeepingFiles(::LocalTitleId) },
    ) { profile, titles -> KeptLocalTitles(everything = profile.isNotEmpty(), titles.toSet()) }.distinctUntilChanged()

    suspend fun current(): KeptLocalTitles = changes().first()

    suspend fun keep(title: LocalTitleId, keeps: Boolean) {
        handler.await { sync_local_sourceQueries.keepFiles(title.type, title.folder, keeps) }
    }

    /** Keeps the files of every title, each of which joins the library of the profile in use ([KeptTitlesJoining]). */
    suspend fun keepEverything() {
        val profile = checkNotNull(profiles.getProfileById(profileStore.currentProfileId))
        // Turned on again, it takes in what was taken out before
        handler.await { sync_local_sourceQueries.forgetJoined() }
        keepEverythingFor(profile.uuid)
    }

    /** What is here stays, as downloads. */
    fun stopKeepingEverything() = keepEverythingFor("")

    private fun keepEverythingFor(profileUuid: String) {
        preferences.localFilesKeptFor.set(profileUuid)
        // The server's page shows which devices take every title by themselves
        runs.request()
    }
}
