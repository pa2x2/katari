package app.katari.upgrade.migrations

import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import eu.kanade.domain.source.service.LegacyMigrationFlagsConversion
import tachiyomi.core.common.util.lang.withIOContext

class MigrationOptionsMigration : Migration {
    override val name = "migration_options"
    override val version = 92

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val profileStore = graph.profileStore
        val profileDatabase = graph.profileDatabase
        val profileIds = profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            LegacyMigrationFlagsConversion.convert(profileStore.profileStore(profileId))
        }
    }
}
