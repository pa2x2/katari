package app.katari.upgrade.migrations

import app.katari.library.update.legacy.LegacyExcludedSourcesConversion
import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import tachiyomi.core.common.util.lang.withIOContext

/** Keeps every source that was switched off for library updates paused until resumed, now that pauses can end. */
class SourceUpdatePausesMigration : Migration {
    override val name = "source_update_pauses"
    override val version = 72

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val profileStore = graph.profileStore
        val profileDatabase = graph.profileDatabase
        val profileIds = profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            LegacyExcludedSourcesConversion.convert(profileStore.profileStore(profileId))
        }
    }
}
