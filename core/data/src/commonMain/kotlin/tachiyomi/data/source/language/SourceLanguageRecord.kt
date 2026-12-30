package tachiyomi.data.source.language

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.profiles.core.ProfileDatabase
import app.katari.profiles.core.ProfileStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.source.language.SourceLanguages
import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.json.Json
import tachiyomi.data.DatabaseHandler

/**
 * Copies the languages each profile uses sources in from its settings to the database, whose queries leave chapters in
 * the others out by them. The settings stay the owner, and every profile's are copied, since work in the background
 * reads the chapters of profiles that aren't open.
 */
@Inject
@SingleIn(AppScope::class)
class SourceLanguageRecord(
    private val handler: DatabaseHandler,
    private val profiles: ProfileDatabase,
    private val profileStore: ProfileStore,
    private val json: Json,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(scope: CoroutineScope) {
        profiles.subscribeProfiles()
            .map { all -> all.map { it.id } }
            .distinctUntilChanged()
            .flatMapLatest { ids -> ids.map(::languagesOf).merge() }
            .onEach { (profileId, languages) -> record(profileId, languages) }
            .launchIn(scope)
    }

    private fun languagesOf(profileId: Long) =
        SourcePreferences(profileStore.profileStore(profileId), json).enabledLanguages.changes()
            .map { profileId to SourceLanguages(it).keys }
            .distinctUntilChanged()

    private suspend fun record(profileId: Long, languages: Set<String>) {
        handler.await(inTransaction = true) {
            // Deleted since its languages were read, it can't be named by a row any more
            profilesQueries.getProfileById(profileId).awaitAsOneOrNull() ?: return@await
            val recorded = source_languagesQueries.getByProfile(profileId).awaitAsList().toSet()
            if (recorded == languages) return@await
            (recorded - languages).forEach { source_languagesQueries.delete(profileId, it) }
            (languages - recorded).forEach { source_languagesQueries.insert(profileId, it) }
            source_languagesQueries.refreshHiddenOfProfile(profileId).await()
        }
    }
}
