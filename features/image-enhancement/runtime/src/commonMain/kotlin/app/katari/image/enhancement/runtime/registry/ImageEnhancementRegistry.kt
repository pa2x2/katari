package app.katari.image.enhancement.runtime.registry

import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider
import app.katari.image.enhancement.api.step.ImageEnhancementStepId
import app.katari.image.enhancement.spi.contribution.ImageEnhancementProviderContribution
import app.katari.image.enhancement.spi.server.ImageEnhancementServerSetup
import app.katari.image.enhancement.spi.step.ImageEnhancementStep

/** Providers in the catalog, their steps and their presets. */
internal class ImageEnhancementRegistry(
    contributions: List<ImageEnhancementProviderContribution>,
) {
    private val ordered = contributions.sortedWith(
        compareBy(ImageEnhancementProviderContribution::order, { it.provider.id.value }),
    )
    val providers: List<KnownImageEnhancementProvider> = ordered.map(ImageEnhancementProviderContribution::provider)
    val presets: List<ImageEnhancementPreset> = ordered.flatMap(ImageEnhancementProviderContribution::presets)
    val servers: List<Pair<KnownImageEnhancementProvider, ImageEnhancementServerSetup>> =
        ordered.mapNotNull { contribution -> contribution.server?.let { contribution.provider to it } }
    private val presetsById = presets.associateBy(ImageEnhancementPreset::id)
    private val stepsById = ordered.flatMap(ImageEnhancementProviderContribution::implementations)
        .associateBy { it.catalogEntry.id }

    init {
        requireUnique(ordered.map { it.provider.id.value }, "providers")
        requireUnique(ordered.flatMap { it.steps }.map { it.id.value }, "steps")
        requireUnique(presets.map { it.id.value }, "presets")
    }

    fun preset(id: ImageEnhancementPresetId): ImageEnhancementPreset? = presetsById[id]

    /** The step's implementation, or null when its provider is not in this build. */
    fun step(id: ImageEnhancementStepId): ImageEnhancementStep? = stepsById[id]

    private fun requireUnique(ids: List<String>, what: String) {
        val repeated = ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        require(repeated.isEmpty()) { "Image enhancement $what declared more than once: $repeated" }
    }
}
