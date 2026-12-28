package app.katari.upgrade.migrations

import app.katari.library.display.legacy.LegacyItemsPerRowConversion
import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import tachiyomi.core.common.util.lang.withIOContext

class CoverSizeMigration : Migration {
    override val name = "cover_size"
    override val version = 87

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val profileStore = graph.profileStore
        val profileDatabase = graph.profileDatabase
        val profileIds = profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            LegacyItemsPerRowConversion.convert(profileStore.profileStore(profileId))
        }
    }
}
