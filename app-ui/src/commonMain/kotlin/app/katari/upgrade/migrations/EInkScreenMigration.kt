package app.katari.upgrade.migrations

import app.katari.entry.interactions.reader.eink.LegacyEInkFlashConversion
import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import tachiyomi.core.common.util.lang.withIOContext

/** Turns the comic reader's flash on page change into the e-ink screen switch both readers share, in every profile. */
class EInkScreenMigration : Migration {
    override val name = "e_ink_screen"
    override val version = 122

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val profileStore = graph.profileStore
        val profileIds = graph.profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            LegacyEInkFlashConversion.convert(profileStore.profileStore(profileId))
        }
    }
}
