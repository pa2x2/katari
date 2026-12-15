package eu.kanade.presentation.more.settings.screen.imageenhancement

import androidx.compose.runtime.Composable
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.entry.interactions.media.EntryViewerSettingsFeature
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import app.katari.model.artifacts.ui.usage.ModelArtifactUse
import app.katari.model.artifacts.ui.usage.ModelArtifactUser
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Image enhancement's models: those of every preset, in use for the upscaling every series starts with. A series' own
 * pick isn't counted; its reader asks to download the model again.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class ImageEnhancementModelUser(
    private val catalog: EnhancementCatalog,
    private val viewerSettings: () -> EntryViewerSettingsFeature,
) : ModelArtifactUser {
    override val knownModels: Set<ModelArtifactId> by lazy {
        catalog.presets.value.filter {
            it.work is ImageSteps
        }.flatMap { catalog.models(it.id) }.mapTo(mutableSetOf()) { it.id }
    }

    override fun observeUses(): Flow<Map<ModelArtifactId, ModelArtifactUse>> {
        val manga = viewerSettings().destinations.map { it.settings }.filterIsInstance<MangaReaderSettings>()
            .firstOrNull() ?: return flowOf(emptyMap())
        return manga.display.imageEnhancementPreset.profilePreference.changes().map { preset ->
            if (preset.isEmpty()) return@map emptyMap()
            catalog.models(EnhancementPresetId(preset)).associate { it.id to UpscalingUse }
        }
    }

    private object UpscalingUse : ModelArtifactUse {
        @Composable
        override fun label(): String = stringResource(MR.strings.image_enhancement_models_used)

        @Composable
        override fun deleteMessage(size: String): String =
            stringResource(MR.strings.image_enhancement_models_delete_message, size)
    }
}
