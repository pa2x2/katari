package app.katari.enhancement.api

import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.provider.EnhancementDisclosure
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import app.katari.enhancement.api.server.ImageEnhancementServer
import app.katari.enhancement.api.server.ImageEnhancementServerUpscaler
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The enhancement providers and their presets, for every medium: what a preset's work is decides who runs it.
 */
interface EnhancementCatalog {
    /** Every provider in the catalog, including those this build or device can't run, with the reason. */
    val providers: List<KnownEnhancementProvider>

    /** The presets of the providers in the catalog, in the providers' order; they change as the user adds models. */
    val presets: StateFlow<List<EnhancementPreset>>

    /** The servers of the user's own that providers enhance on, in the providers' order. */
    val servers: Flow<List<ImageEnhancementServer>>

    /** Opens the setup of [provider]'s server, when it has one. */
    suspend fun openServerSetup(provider: EnhancementProviderId)

    /** Records that the user accepted [disclosure], so its provider's server receives images from now on. */
    suspend fun acknowledge(disclosure: EnhancementDisclosure)

    /** Asks each server that is set up for what it offers now, which may change [presets]. */
    suspend fun refreshServers()

    /** The server upscaler [preset] picks, which a device can name without the server; null for any other preset. */
    fun serverUpscaler(preset: EnhancementPresetId): ImageEnhancementServerUpscaler?

    /** The models [preset] needs; empty when its provider isn't included. */
    fun models(preset: EnhancementPresetId): List<ModelArtifactDescriptor>
}
