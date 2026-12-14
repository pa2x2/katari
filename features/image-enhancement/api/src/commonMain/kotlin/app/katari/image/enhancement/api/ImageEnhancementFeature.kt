package app.katari.image.enhancement.api

import app.katari.image.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.image.enhancement.api.preparation.ReadyImageEnhancement
import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.request.ImageEnhancementRequest
import app.katari.image.enhancement.api.result.ImageEnhancementExecution

/**
 * Domain-agnostic enhancement of still images by a preset's steps.
 *
 * [prepare] reports every prerequisite (the preset, model downloads, the provider's setup) before [enhance] may run,
 * and whether the image needs enhancing at all.
 */
interface ImageEnhancementFeature {
    /** The presets of the providers in this build, in the providers' order. */
    val presets: List<ImageEnhancementPreset>

    suspend fun prepare(request: ImageEnhancementRequest): ImageEnhancementPreparation

    suspend fun enhance(ready: ReadyImageEnhancement): ImageEnhancementExecution
}
