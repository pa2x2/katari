package app.katari.enhancement.api

import app.katari.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.enhancement.api.preparation.ReadyImageEnhancement
import app.katari.enhancement.api.request.ImageEnhancementRequest
import app.katari.enhancement.api.result.ImageEnhancementExecution
import app.katari.enhancement.api.result.KeptEnhancedImages

/**
 * Domain-agnostic enhancement of still images by the steps of an [EnhancementCatalog] preset.
 *
 * [prepare] reports every prerequisite (the preset, model downloads, the provider's setup) before [enhance] may run,
 * and whether the image needs enhancing at all.
 */
interface ImageEnhancementFeature {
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
