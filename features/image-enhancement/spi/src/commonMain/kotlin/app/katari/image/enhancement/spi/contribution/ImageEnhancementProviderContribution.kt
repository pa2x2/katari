package app.katari.image.enhancement.spi.contribution

import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.provider.ImageEnhancementBuildAvailability
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider
import app.katari.image.enhancement.api.step.KnownImageEnhancementStep
import app.katari.image.enhancement.spi.server.ImageEnhancementServerSetup
import app.katari.image.enhancement.spi.step.ImageEnhancementStep

/**
 * Everything one provider contributes: its catalog entry, its steps, its presets, and the [server] setup of one that
 * enhances on a server of the user's own.
 *
 * A provider excluded from the build, or that can't run where the app runs, contributes its catalog without
 * [implementations], so hosts can list it and explain why it cannot be chosen.
 */
data class ImageEnhancementProviderContribution(
    val provider: KnownImageEnhancementProvider,
    val steps: List<KnownImageEnhancementStep>,
    val implementations: List<ImageEnhancementStep> = emptyList(),
    val presets: List<ImageEnhancementPreset> = emptyList(),
    val server: ImageEnhancementServerSetup? = null,
    val order: Int = 0,
) {
    init {
        require(steps.all { it.provider == provider.id }) {
            "Image enhancement provider ${provider.id.value} lists steps of another provider"
        }
        require(presets.all { it.provider == provider.id }) {
            "Image enhancement provider ${provider.id.value} lists presets of another provider"
        }
        val ids = steps.map { it.id }.toSet()
        require(presets.all { ids.containsAll(it.greySteps + it.colourSteps) }) {
            "Image enhancement provider ${provider.id.value} presets name steps it does not list"
        }
        val included = provider.buildAvailability == ImageEnhancementBuildAvailability.Included
        require(implementations.map { it.catalogEntry }.toSet() == if (included) steps.toSet() else emptySet()) {
            "Image enhancement provider ${provider.id.value} must implement exactly its steps when included"
        }
    }
}
