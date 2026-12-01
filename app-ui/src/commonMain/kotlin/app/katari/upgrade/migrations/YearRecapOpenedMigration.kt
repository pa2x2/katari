package app.katari.upgrade.migrations

import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationContext
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.util.lang.withIOContext

/**
 * Which year recap was opened moved from each device's own state to a row sync carries to the person's other devices,
 * so a recap opened before the update stays opened.
 */
class YearRecapOpenedMigration : Migration {
    override val version: Float = 115f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean = withIOContext {
        val profileIds = migrationContext.profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }

        profileIds.forEach { profileId ->
            val opened = migrationContext.profileStore.profileStore(profileId)
                .getString(Preference.appStateKey("statistics_last_opened_year_recap"), "")
            if (!opened.isSet()) return@forEach
            opened.get().takeIf { it.isNotEmpty() }?.let {
                migrationContext.statisticsRecapRepository.setOpenedYearRecap(profileId, it)
            }
            opened.delete()
        }

        return@withIOContext true
    }
}
