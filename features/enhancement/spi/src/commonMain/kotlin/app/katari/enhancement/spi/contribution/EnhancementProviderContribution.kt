package app.katari.enhancement.spi.contribution

import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.provider.EnhancementBuildAvailability
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import app.katari.enhancement.api.step.KnownImageEnhancementStep
import app.katari.enhancement.spi.server.ImageEnhancementServerSetup
import app.katari.enhancement.spi.step.ImageEnhancementStep

/**
 * Everything one provider contributes: its catalog entry, its steps, its presets, and the [server] setup of one that
 * enhances on a server of the user's own.
 *
 * A provider excluded from the build, or that can't run where the app runs, contributes its catalog without
 * [implementations], so hosts can list it and explain why it cannot be chosen.
 */
data class EnhancementProviderContribution(
    val provider: KnownEnhancementProvider,
    val steps: List<KnownImageEnhancementStep>,
    val implementations: List<ImageEnhancementStep> = emptyList(),
    val presets: List<EnhancementPreset> = emptyList(),
    val server: ImageEnhancementServerSetup? = null,
    val order: Int = 0,
) {
    init {
        require(steps.all { it.provider == provider.id }) {
            "Enhancement provider ${provider.id.value} lists steps of another provider"
        }
        require(presets.all { it.provider == provider.id }) {
            "Enhancement provider ${provider.id.value} lists presets of another provider"
        }
        val ids = steps.map { it.id }.toSet()
        require(presets.all { ids.containsAll(it.greySteps + it.colourSteps) }) {
            "Enhancement provider ${provider.id.value} presets name steps it does not list"
        }
        val included = provider.buildAvailability == EnhancementBuildAvailability.Included
        require(implementations.map { it.catalogEntry }.toSet() == if (included) steps.toSet() else emptySet()) {
            "Enhancement provider ${provider.id.value} must implement exactly its steps when included"
        }
    }
}
