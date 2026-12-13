package app.katari.upgrade.migrations

import app.katari.profiles.core.ProfileConstants
import app.katari.text.recognition.api.configuration.LegacyProviderIdConversion
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationContext
import kotlinx.coroutines.flow.first
import tachiyomi.core.common.util.lang.withIOContext

/**
 * The on-device text recognition provider now runs its models on ncnn and is named for its open models instead of
 * the engine it ran on before. Each profile's saved choices follow the new IDs, and the models downloaded for the old
 * engine, which nothing reads any more, are deleted; the new ones download when next needed.
 */
class OpenModelsMigration : Migration {
    override val version: Float = 124f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean = withIOContext {
        val profileIds = migrationContext.profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }
        profileIds.forEach { LegacyProviderIdConversion.convert(migrationContext.profileStore.profileStore(it)) }

        val store = migrationContext.modelArtifactStore
        store.observeStored().first()
            .map { it.descriptor.id }
            .filter { LegacyProviderIdConversion.isLegacy(it.value) }
            .forEach { store.delete(it) }

        return@withIOContext true
    }
}
