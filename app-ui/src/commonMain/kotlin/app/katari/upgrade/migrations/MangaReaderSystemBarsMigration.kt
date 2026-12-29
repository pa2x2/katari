package app.katari.upgrade.migrations

import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import tachiyomi.core.common.util.lang.withIOContext

/**
 * Converts the manga reader's Fullscreen setting into separate status bar and navigation bar settings.
 *
 * A profile that turned Fullscreen off saw both bars, so it keeps both shown. An enabled or untouched Fullscreen
 * matches the new defaults, which hide both bars.
 */
class MangaReaderSystemBarsMigration : Migration {
    override val name = "manga_reader_system_bars"
    override val version = 68

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val profileStore = graph.profileStore
        val profileDatabase = graph.profileDatabase
        val profileIds = profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            val store = profileStore.profileStore(profileId)
            val legacyFullscreen = store.getBoolean(LEGACY_FULLSCREEN, true)
            if (legacyFullscreen.isSet()) {
                if (!legacyFullscreen.get()) {
                    store.getBoolean(MangaReaderSettings.SHOW_STATUS_BAR_PREFERENCE_KEY, false).set(true)
                    store.getBoolean(MangaReaderSettings.SHOW_NAVIGATION_BAR_PREFERENCE_KEY, false).set(true)
                }
                legacyFullscreen.delete()
            }
        }
    }

    private companion object {
        const val LEGACY_FULLSCREEN = "fullscreen"
    }
}
