package app.katari.upgrade.migrations

import app.katari.profiles.core.ProfileConstants
import app.katari.text.recognition.api.configuration.TextRecognitionPreferenceKeys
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

        profileIds.forEach { profileId ->
            val store = migrationContext.profileStore.profileStore(profileId)
            val provider = store.getString(TextRecognitionPreferenceKeys.PROVIDER, "")
            if (provider.get() == RETIRED_PROVIDER) provider.set(PROVIDER)
            store.getStringSet(TextRecognitionPreferenceKeys.OVERRIDE_LANGUAGES, emptySet()).get().forEach { language ->
                val selection = store.getString(TextRecognitionPreferenceKeys.SELECTION.key(language), "")
                // A selection is its kind followed by one or two IDs, each after a colon.
                val parts = selection.get().split(':')
                val renamed = listOf(parts.first()) + parts.drop(1).map(::renamed)
                if (renamed != parts) selection.set(renamed.joinToString(":"))
            }
        }

        val store = migrationContext.modelArtifactStore
        store.observeStored().first()
            .map { it.descriptor.id }
            .filter { it.value.startsWith(RETIRED_PREFIX) }
            .forEach { store.delete(it) }

        return@withIOContext true
    }

    private fun renamed(id: String): String =
        if (id.startsWith(RETIRED_PREFIX)) "$PROVIDER." + id.removePrefix(RETIRED_PREFIX) else id

    private companion object {
        const val RETIRED_PROVIDER = "onnx"
        const val RETIRED_PREFIX = "$RETIRED_PROVIDER."
        const val PROVIDER = "open-models"
    }
}
