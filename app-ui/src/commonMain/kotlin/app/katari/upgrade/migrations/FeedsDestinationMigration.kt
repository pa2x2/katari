package app.katari.upgrade.migrations

import app.katari.core.common.CustomPreferences
import app.katari.core.common.HomeScreenTabs
import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationContext
import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.serialization.json.Json
import tachiyomi.core.common.util.lang.withIOContext

/**
 * Feeds left Browse for a home destination of their own, which new installs start without. A profile that had feeds
 * showing keeps them: Feeds joins its navigation right after Browse, which puts it in the dock's menu when the dock is
 * full. The "Enable feeds" switch it replaces is dropped.
 */
class FeedsDestinationMigration : Migration {
    override val version: Float = 126f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean = withIOContext {
        val json = Json { ignoreUnknownKeys = true }
        val profileIds = migrationContext.profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            val store = migrationContext.profileStore.profileStore(profileId)
            val enableFeeds = store.getBoolean(ENABLE_FEEDS_KEY, true)
            val hadFeeds = enableFeeds.get() && SourcePreferences(store, json).savedFeeds.get().isNotEmpty()
            enableFeeds.delete()
            if (!hadFeeds) return@forEach

            val preferences = CustomPreferences(store)
            preferences.homeScreenTabs.set(preferences.homeScreenTabs.get() + HomeScreenTabs.Feeds.name)
            if (preferences.homeScreenTabOrder.isSet()) {
                val order = preferences.homeScreenTabOrder.get().filterNot { it == HomeScreenTabs.Feeds }
                val afterBrowse = order.indexOf(HomeScreenTabs.Browse) + 1
                preferences.homeScreenTabOrder.set(
                    order.toMutableList().apply { add(afterBrowse.takeIf { it > 0 } ?: size, HomeScreenTabs.Feeds) },
                )
            }
        }

        return@withIOContext true
    }

    private companion object {
        const val ENABLE_FEEDS_KEY = "enable_feeds"
    }
}
