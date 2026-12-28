package app.katari.upgrade.migrations

import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import tachiyomi.core.common.preference.getEnumSet
import tachiyomi.core.common.util.lang.withIOContext

class VerticalNavigatorMigration : Migration {
    override val name = "vertical_navigator"
    override val version = 91

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val profileStore = graph.profileStore
        val profileDatabase = graph.profileDatabase
        val profileIds = profileDatabase.getProfiles(includeArchived = true).map { it.id }

        profileIds.forEach { profileId ->
            val store = profileStore.profileStore(profileId)
            val oldVerticalNavigator = store.getBoolean("pref_webtoon_vertical_navigator", true)
            if (oldVerticalNavigator.get()) {
                store.getEnumSet(
                    MangaReaderSettings.VERTICAL_NAVIGATOR_PREFERENCE_KEY,
                    emptySet<ReadingMode>(),
                ).set(setOf(ReadingMode.WEBTOON, ReadingMode.CONTINUOUS_VERTICAL))
            }
            if (oldVerticalNavigator.isSet()) oldVerticalNavigator.delete()

            val oldVerticalNavigatorOnLeft = store.getBoolean("pref_webtoon_vertical_navigator_on_left", false)
            if (oldVerticalNavigatorOnLeft.isSet()) {
                store.getBoolean(
                    MangaReaderSettings.VERTICAL_NAVIGATOR_ON_LEFT_PREFERENCE_KEY,
                    false,
                ).set(oldVerticalNavigatorOnLeft.get())
                oldVerticalNavigatorOnLeft.delete()
            }
        }
    }
}
