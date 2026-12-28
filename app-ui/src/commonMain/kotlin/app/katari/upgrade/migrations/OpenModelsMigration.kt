package app.katari.upgrade.migrations

import app.katari.profiles.core.ProfileConstants
import app.katari.text.recognition.api.configuration.LegacyProviderIdConversion
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import kotlinx.coroutines.flow.first
import tachiyomi.core.common.util.lang.withIOContext

/**
 * The on-device text recognition provider now runs its models on ncnn and is named for its open models instead of
 * the engine it ran on before. Each profile's saved choices follow the new IDs, and the models downloaded for the old
 * engine, which nothing reads any more, are deleted; the new ones download when next needed.
 */
class OpenModelsMigration : Migration {
    override val name = "open_models"
    override val version = 124

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val profileIds = graph.profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }
        profileIds.forEach { LegacyProviderIdConversion.convert(graph.profileStore.profileStore(it)) }

        val store = graph.modelArtifactStore
        store.observeStored().first()
            .map { it.descriptor.id }
            .filter { LegacyProviderIdConversion.isLegacy(it.value) }
            .forEach { store.delete(it) }
    }
}
