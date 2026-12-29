package app.katari.upgrade.migrations

import app.katari.entry.interactions.reader.settings.LegacyPageTransitionsConversion
import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import tachiyomi.core.common.util.lang.withIOContext

class PageTurnMigration : Migration {
    override val name = "page_turn"
    override val version = 122

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val profileStore = graph.profileStore
        val profileDatabase = graph.profileDatabase
        val profileIds = profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            LegacyPageTransitionsConversion.convert(profileStore.profileStore(profileId))
        }
    }
}
