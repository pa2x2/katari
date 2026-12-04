package app.katari.upgrade.migrations

import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationContext
import eu.kanade.domain.source.model.SourceFeedAnchor
import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.util.lang.withIOContext

/**
 * Where the person is in each feed, its "seen before" line and the feed picked in each tab moved from each device's
 * own state to rows sync carries to the person's other devices ([eu.kanade.domain.source.feed.FeedStateRepository]),
 * so a feed opens where it was left before the update. The feeds' loaded items stay where they are.
 */
class FeedStatesMigration : Migration {
    override val version: Float = 119f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean = withIOContext {
        val repository = migrationContext.feedStateRepository
        val json = Json { ignoreUnknownKeys = true }
        val profileIds = migrationContext.profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            val store = migrationContext.profileStore.profileStore(profileId)
            val preferences = SourcePreferences(store, json)
            val feedIds = preferences.savedFeeds.get().map { it.id }.toSet()

            store.getAll().keys.filter { it.startsWith(ANCHOR_PREFIX) }.forEach { key ->
                val feedId = key.removePrefix(ANCHOR_PREFIX)
                val anchor = store.getString(key, "")
                if (feedId in feedIds) {
                    runCatching { json.decodeFromString<SourceFeedAnchor>(anchor.get()) }.getOrNull()?.let {
                        val item = it.resolvedItem()
                        val loaded = runCatching { preferences.feedTimeline(feedId).get().resolvedItems() }.getOrNull()
                        val index = loaded?.indexOf(item)?.takeIf { index -> index >= 0 }
                        repository.savePosition(profileId, feedId, item, index, it.scrollOffset)
                    }
                }
                anchor.delete()
            }

            feedIds.forEach { feedId ->
                val timeline = preferences.feedTimeline(feedId)
                if (!timeline.isSet()) return@forEach
                val saved = runCatching { timeline.get() }.getOrNull() ?: return@forEach
                saved.newItems?.let { repository.saveNewItems(profileId, feedId, it) }
                timeline.set(saved.copy(newItems = null))
            }

            val pickedAt = System.currentTimeMillis()
            listOf("selected_source_feed_id", "selected_video_source_feed_id").forEach { name ->
                val selected = store.getString(Preference.appStateKey(name), "")
                if (!selected.isSet()) return@forEach
                selected.get().takeIf { it in feedIds }?.let { repository.select(profileId, it, pickedAt) }
                selected.delete()
            }
        }

        return@withIOContext true
    }

    private companion object {
        val ANCHOR_PREFIX = Preference.appStateKey("source_feed_anchor_")
    }
}
