package app.katari.image.enhancement.ui.preset

import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.runs
import app.katari.image.enhancement.api.user.UserUpscalerDescription
import app.katari.image.enhancement.api.user.UserUpscalers
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.observe
import app.katari.model.artifacts.api.state.ModelArtifactFailure
import app.katari.model.artifacts.api.state.ModelArtifactState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Whether the upscaling a setting picks can run on this device, and what it waits for until it can. */
sealed interface ImageEnhancementPresetStatus {
    data object Off : ImageEnhancementPresetStatus

    /**
     * The setting names a [preset] this device can't run, such as an added model picked on another device, which
     * [model] describes, or one whose provider this build or device leaves out.
     */
    data class Unavailable(val preset: String, val model: UserUpscalerDescription?) : ImageEnhancementPresetStatus

    data class Models(
        val preset: ImageEnhancementPreset,
        val models: List<ModelArtifactDescriptor>,
        val states: Map<ModelArtifactDescriptor, ModelArtifactState>,
    ) : ImageEnhancementPresetStatus {
        val ready: Boolean
            get() = models.all { states[it] is ModelArtifactState.Installed }

        /** The models a download has to be approved for: those neither downloaded nor on their way. */
        val toDownload: List<ModelArtifactDescriptor>
            get() = models.filter { model ->
                states[model].let {
                    it == null || it == ModelArtifactState.NotInstalled ||
                        it is ModelArtifactState.Failed
                }
            }

        val failure: ModelArtifactFailure?
            get() = models.firstNotNullOfOrNull { (states[it] as? ModelArtifactState.Failed)?.failure }
    }
}

/**
 * Where the upscaling setting's [preset] stands, following its models' downloads and the presets, which change as the
 * user adds and removes models; empty is off.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun ImageEnhancementFeature.observePresetStatus(
    store: ModelArtifactStore,
    upscalers: UserUpscalers,
    preset: String,
): Flow<ImageEnhancementPresetStatus> {
    if (preset.isEmpty()) return flowOf(ImageEnhancementPresetStatus.Off)
    return presets
        .map { all -> all.firstOrNull { it.id.value == preset && runs(it) } }
        .distinctUntilChanged()
        .flatMapLatest { known ->
            if (known == null) {
                val added = runCatching { ImageEnhancementPresetId(preset) }.getOrNull()
                    ?.let(upscalers::description)
                    ?: flowOf(null)
                return@flatMapLatest added.map { ImageEnhancementPresetStatus.Unavailable(preset, it) }
            }
            val models = models(known.id)
            store.observe(models).map { ImageEnhancementPresetStatus.Models(known, models, it) }
        }
}

/** The states of every preset's models, for a list of the presets to choose from. */
@OptIn(ExperimentalCoroutinesApi::class)
fun ImageEnhancementFeature.observePresetModels(
    store: ModelArtifactStore,
): Flow<Map<ModelArtifactDescriptor, ModelArtifactState>> =
    presets
        .map { all -> all.flatMap { models(it.id) }.distinct() }
        .distinctUntilChanged()
        .flatMapLatest { store.observe(it) }
