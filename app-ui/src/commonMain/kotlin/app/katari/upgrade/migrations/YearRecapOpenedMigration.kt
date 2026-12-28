package app.katari.upgrade.migrations

import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.util.lang.withIOContext

/**
 * Which year recap was opened moved from each device's own state to a row sync carries to the person's other devices,
 * so a recap opened before the update stays opened.
 */
class YearRecapOpenedMigration : Migration {
    override val name = "year_recap_opened"
    override val version = 115

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val profileIds = graph.profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            val opened = graph.profileStore.profileStore(profileId)
                .getString(Preference.appStateKey("statistics_last_opened_year_recap"), "")
            if (!opened.isSet()) return@forEach
            opened.get().takeIf { it.isNotEmpty() }?.let {
                graph.statisticsRecapRepository.setOpenedYearRecap(profileId, it)
            }
            opened.delete()
        }
    }
}
