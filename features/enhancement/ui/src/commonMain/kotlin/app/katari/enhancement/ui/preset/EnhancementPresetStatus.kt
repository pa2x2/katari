package app.katari.enhancement.ui.preset

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.PlayerShaderLimit
import app.katari.enhancement.api.preset.limit
import app.katari.enhancement.api.provider.unavailableReason
import app.katari.enhancement.api.server.ImageEnhancementServerUpscaler
import app.katari.enhancement.api.user.UserUpscalerDescription
import app.katari.enhancement.api.user.UserUpscalers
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
sealed interface EnhancementPresetStatus {
    data object Off : EnhancementPresetStatus

    /**
     * The setting names a [preset] this device can't run: what [missing] names, or, when it is null, one whose provider
     * this build or device leaves out.
     */
    data class Unavailable(val preset: String, val missing: Missing?) : EnhancementPresetStatus {
        sealed interface Missing {
            val name: String

            /** A model added on another device, as the profile describes it. */
            data class Model(val description: UserUpscalerDescription) : Missing {
                override val name: String get() = description.name
            }

            /** An upscaler of a server this device isn't set up with. */
            data class ServerUpscaler(val upscaler: ImageEnhancementServerUpscaler) : Missing {
                override val name: String get() = upscaler.name
            }
        }
    }

    /** The setting names a [preset] this device has but whose work no viewer here runs, for the work's [limit]. */
    data class CantRunHere(val preset: EnhancementPreset, val limit: PlayerShaderLimit) : EnhancementPresetStatus

    data class Models(
        val preset: EnhancementPreset,
        val models: List<ModelArtifactDescriptor>,
        val states: Map<ModelArtifactDescriptor, ModelArtifactState>,
    ) : EnhancementPresetStatus {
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
fun EnhancementCatalog.observePresetStatus(
    store: ModelArtifactStore,
    upscalers: UserUpscalers,
    preset: String,
): Flow<EnhancementPresetStatus> {
    if (preset.isEmpty()) return flowOf(EnhancementPresetStatus.Off)
    return presets
        .map { all -> all.firstOrNull { it.id.value == preset && unavailableReason(it.provider) == null } }
        .distinctUntilChanged()
        .flatMapLatest { known ->
            if (known == null) {
                val id = runCatching { EnhancementPresetId(preset) }.getOrNull()
                val server = id?.let(::serverUpscaler)
                if (server != null) {
                    val missing = EnhancementPresetStatus.Unavailable.Missing.ServerUpscaler(server)
                    return@flatMapLatest flowOf(EnhancementPresetStatus.Unavailable(preset, missing))
                }
                val added = id?.let(upscalers::description) ?: flowOf(null)
                return@flatMapLatest added.map { description ->
                    EnhancementPresetStatus.Unavailable(
                        preset,
                        description?.let { EnhancementPresetStatus.Unavailable.Missing.Model(it) },
                    )
                }
            }
            known.work.limit?.let { return@flatMapLatest flowOf(EnhancementPresetStatus.CantRunHere(known, it)) }
            val models = models(known.id)
            store.observe(models).map { EnhancementPresetStatus.Models(known, models, it) }
        }
}

/** The states of every preset's models, for a list of the presets to choose from. */
@OptIn(ExperimentalCoroutinesApi::class)
fun EnhancementCatalog.observePresetModels(
    store: ModelArtifactStore,
): Flow<Map<ModelArtifactDescriptor, ModelArtifactState>> =
    presets
        .map { all -> all.flatMap { models(it.id) }.distinct() }
        .distinctUntilChanged()
        .flatMapLatest { store.observe(it) }
