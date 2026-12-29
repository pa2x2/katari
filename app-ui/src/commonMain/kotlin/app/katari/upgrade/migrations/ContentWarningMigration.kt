package app.katari.upgrade.migrations

import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import eu.kanade.domain.source.service.LegacyNsfwSourceConversion
import tachiyomi.core.common.util.lang.withIOContext

class ContentWarningMigration : Migration {
    override val name = "content_warning"
    override val version = 76

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val profileStore = graph.profileStore
        val profileDatabase = graph.profileDatabase
        val profileIds = profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            LegacyNsfwSourceConversion.convert(profileStore.profileStore(profileId))
        }
    }
}
