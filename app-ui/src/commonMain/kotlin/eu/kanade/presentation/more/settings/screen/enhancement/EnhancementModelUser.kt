package eu.kanade.presentation.more.settings.screen.enhancement

import androidx.compose.runtime.Composable
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.EnhancementWork
import app.katari.entry.interactions.media.EntryViewerSettingsFeature
import app.katari.entry.interactions.settings.PictureEnhancementSettings
import app.katari.entry.viewer.settings.ViewerSettingsProvider
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.ui.usage.ModelArtifactUse
import app.katari.model.artifacts.ui.usage.ModelArtifactUser
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.reflect.KClass

/**
 * The models of every preset of the [work] kind, in use for the upscaling a viewer's series start with: the one whose
 * settings [settingsOf] finds. A series' own pick isn't counted; its viewer asks to download the model again.
 */
class EnhancementModelUser(
    private val catalog: EnhancementCatalog,
    private val viewerSettings: () -> EntryViewerSettingsFeature,
    private val work: KClass<out EnhancementWork>,
    private val settingsOf: (ViewerSettingsProvider) -> PictureEnhancementSettings?,
    /** Says what asks for a deleted model again, with its download size as the argument. */
    deleteMessage: StringResource,
) : ModelArtifactUser {
    override val knownModels: Set<ModelArtifactId> by lazy {
        catalog.presets.value.filter { work.isInstance(it.work) }
            .flatMap { catalog.models(it.id) }
            .mapTo(mutableSetOf()) { it.id }
    }

    private val use = UpscalingUse(deleteMessage)

    override fun observeUses(): Flow<Map<ModelArtifactId, ModelArtifactUse>> {
        val settings = viewerSettings().destinations.firstNotNullOfOrNull { settingsOf(it.settings) }
            ?: return flowOf(emptyMap())
        return settings.preset.profilePreference.changes().map { preset ->
            if (preset.isEmpty()) return@map emptyMap()
            catalog.models(EnhancementPresetId(preset)).associate { it.id to use }
        }
    }

    private class UpscalingUse(private val deleteMessage: StringResource) : ModelArtifactUse {
        @Composable
        override fun label(): String = stringResource(MR.strings.image_enhancement_models_used)

        @Composable
        override fun deleteMessage(size: String): String = stringResource(deleteMessage, size)
    }
}
