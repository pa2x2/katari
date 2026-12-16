package app.katari.enhancement.runtime.registry

import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import app.katari.enhancement.api.step.ImageEnhancementStepId
import app.katari.enhancement.spi.contribution.EnhancementProviderContribution
import app.katari.enhancement.spi.server.ImageEnhancementServerSetup
import app.katari.enhancement.spi.step.ImageEnhancementStep

/** Providers in the catalog, their steps and their presets. */
internal class EnhancementRegistry(
    contributions: List<EnhancementProviderContribution>,
) {
    private val ordered = contributions.sortedWith(
        compareBy(EnhancementProviderContribution::order, { it.provider.id.value }),
    )
    val providers: List<KnownEnhancementProvider> = ordered.map(EnhancementProviderContribution::provider)
    val presets: List<EnhancementPreset> = ordered.flatMap(EnhancementProviderContribution::presets)
    val servers: List<Pair<KnownEnhancementProvider, ImageEnhancementServerSetup>> =
        ordered.mapNotNull { contribution -> contribution.server?.let { contribution.provider to it } }
    private val presetsById = presets.associateBy(EnhancementPreset::id)
    private val stepsById = ordered.flatMap(EnhancementProviderContribution::implementations)
        .associateBy { it.catalogEntry.id }

    init {
        requireUnique(ordered.map { it.provider.id.value }, "providers")
        requireUnique(ordered.flatMap { it.steps }.map { it.id.value }, "steps")
        requireUnique(presets.map { it.id.value }, "presets")
    }

    fun preset(id: EnhancementPresetId): EnhancementPreset? = presetsById[id]

    /** The step's implementation, or null when its provider is not in this build. */
    fun step(id: ImageEnhancementStepId): ImageEnhancementStep? = stepsById[id]

    private fun requireUnique(ids: List<String>, what: String) {
        val repeated = ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        require(repeated.isEmpty()) { "Enhancement $what declared more than once: $repeated" }
    }
}
