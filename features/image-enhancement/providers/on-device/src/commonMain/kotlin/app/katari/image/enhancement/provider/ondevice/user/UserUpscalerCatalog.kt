package app.katari.image.enhancement.provider.ondevice.user

import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.ImageEnhancementBuildAvailability
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider
import app.katari.image.enhancement.api.step.ImageEnhancementStepId
import app.katari.image.enhancement.api.step.KnownImageEnhancementStep
import app.katari.image.enhancement.api.user.UserUpscaler
import app.katari.image.enhancement.api.user.UserUpscalerDescription
import app.katari.image.enhancement.provider.ondevice.upscaler.NcnnUpscalerStep
import app.katari.image.enhancement.spi.contribution.ImageEnhancementProviderContribution
import app.katari.model.engine.nets.NcnnNets
import java.io.File

/** An added model as it is kept: [directory] holds its net, and [border] is the pixels its net reads past its output. */
internal data class StoredUserUpscaler(
    val model: UserUpscaler,
    val directory: File,
    val border: Int,
) {
    val key: String get() = directory.name

    /** The model under the name [synced] gives it; the rest of its description is what this device has. */
    fun named(synced: UserUpscalerDescription?): StoredUserUpscaler =
        if (synced == null) this else copy(model = model.copy(description = model.description.copy(name = synced.name)))
}

/** The models the user added, listed after the built-in ones, each a step and a preset of its own. */
internal object UserUpscalerCatalog {
    val provider = KnownImageEnhancementProvider(
        id = ImageEnhancementProviderId("user"),
        name = "Your models",
        description = "Models you add from files, such as those on OpenModelDB.",
        processingLocation = "On this device; images never leave it.",
        buildAvailability = ImageEnhancementBuildAvailability.Included,
    )

    /** The preset of a model whose files' digest begins with [key], which also names its step and its folder. */
    fun preset(key: String) = ImageEnhancementPresetId("${provider.id.value}.$key")

    /** The key of an added model's [preset], or null for any other preset. */
    fun key(preset: ImageEnhancementPresetId): String? = preset.value.removePrefix("${provider.id.value}.")
        .takeIf { it.length < preset.value.length }

    fun contribution(models: List<StoredUserUpscaler>, nets: NcnnNets): ImageEnhancementProviderContribution {
        val steps = models.map { stored ->
            stored to KnownImageEnhancementStep(
                id = ImageEnhancementStepId(stored.model.preset.value),
                provider = provider.id,
                displayName = stored.model.description.name,
                description = stored.model.description.summary,
                scale = stored.model.description.scale,
            )
        }
        return ImageEnhancementProviderContribution(
            provider = provider,
            steps = steps.map { it.second },
            implementations = steps.map { (stored, step) ->
                NcnnUpscalerStep(
                    catalogEntry = step,
                    models = emptyList(),
                    slot = step.id.value,
                    file = { _, name -> File(stored.directory, name) },
                    border = stored.border,
                    nets = nets,
                )
            },
            presets = steps.map { (stored, step) ->
                ImageEnhancementPreset(
                    id = stored.model.preset,
                    provider = provider.id,
                    displayName = stored.model.description.name,
                    description = step.description,
                    greySteps = listOf(step.id),
                    colourSteps = listOf(step.id),
                )
            },
            order = 1,
        )
    }
}
