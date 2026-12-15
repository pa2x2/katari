package app.katari.image.enhancement.api

import app.katari.image.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.image.enhancement.api.preparation.ReadyImageEnhancement
import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.ImageEnhancementDisclosure
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider
import app.katari.image.enhancement.api.request.ImageEnhancementRequest
import app.katari.image.enhancement.api.result.ImageEnhancementExecution
import app.katari.image.enhancement.api.result.KeptEnhancedImages
import app.katari.image.enhancement.api.server.ImageEnhancementServer
import app.katari.image.enhancement.api.server.ImageEnhancementServerUpscaler
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Domain-agnostic enhancement of still images by a preset's steps.
 *
 * [prepare] reports every prerequisite (the preset, model downloads, the provider's setup) before [enhance] may run,
 * and whether the image needs enhancing at all.
 */
interface ImageEnhancementFeature {
    /** Every provider in the catalog, including those this build or device can't run, with the reason. */
    val providers: List<KnownImageEnhancementProvider>

    /** The presets of the providers in the catalog, in the providers' order; they change as the user adds models. */
    val presets: StateFlow<List<ImageEnhancementPreset>>

    /** The servers of the user's own that providers enhance on, in the providers' order. */
    val servers: Flow<List<ImageEnhancementServer>>

    /** Opens the setup of [provider]'s server, when it has one. */
    suspend fun openServerSetup(provider: ImageEnhancementProviderId)

    /** Records that the user accepted [disclosure], so its provider's server receives images from now on. */
    suspend fun acknowledge(disclosure: ImageEnhancementDisclosure)

    /** Asks each server that is set up for what it offers now, which may change [presets]. */
    suspend fun refreshServers()

    /** The server upscaler [preset] picks, which a device can name without the server; null for any other preset. */
    fun serverUpscaler(preset: ImageEnhancementPresetId): ImageEnhancementServerUpscaler?

    /** The models [preset]'s steps need, for grey and colour images alike; empty when its provider isn't included. */
    fun models(preset: ImageEnhancementPresetId): List<ModelArtifactDescriptor>

    suspend fun prepare(request: ImageEnhancementRequest): ImageEnhancementPreparation

    /**
     * Enhances the prepared image, or reads it from [kept] or the shared cache when it was enhanced before. One image is
     * enhanced at a time; while this one waits, [onScreen] tells whether it is shown now, which puts it ahead of images
     * that aren't.
     */
    suspend fun enhance(
        ready: ReadyImageEnhancement,
        kept: KeptEnhancedImages?,
        onScreen: () -> Boolean,
    ): ImageEnhancementExecution

    /**
     * Makes sure [kept] holds the prepared image enhanced: it is copied from the shared cache when it is there, and
     * enhanced otherwise.
     */
    suspend fun keep(ready: ReadyImageEnhancement, kept: KeptEnhancedImages): ImageEnhancementExecution
}
