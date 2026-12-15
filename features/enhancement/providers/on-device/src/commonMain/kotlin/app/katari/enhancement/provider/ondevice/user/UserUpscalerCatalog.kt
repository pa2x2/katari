package app.katari.enhancement.provider.ondevice.user

import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.EnhancementPresetName
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.api.provider.EnhancementBuildAvailability
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import app.katari.enhancement.api.step.ImageEnhancementStepId
import app.katari.enhancement.api.step.KnownImageEnhancementStep
import app.katari.enhancement.api.user.UserUpscaler
import app.katari.enhancement.api.user.UserUpscalerDescription
import app.katari.enhancement.provider.ondevice.upscaler.NcnnUpscalerStep
import app.katari.enhancement.provider.ondevice.upscaler.UpscalerNet
import app.katari.enhancement.spi.contribution.EnhancementProviderContribution
import app.katari.model.engine.nets.NcnnNets

/** An added model as it is kept, under [key]. */
internal data class StoredUserUpscaler(val model: UserUpscaler, val key: String, val net: UpscalerNet) {
    /** The model under the name [synced] gives it; the rest of its description is what this device has. */
    fun named(synced: UserUpscalerDescription?): StoredUserUpscaler =
        if (synced == null) this else copy(model = model.copy(description = model.description.copy(name = synced.name)))
}

/** The models the user added, listed after the built-in ones, each a step and a preset of its own. */
internal object UserUpscalerCatalog {
    val provider = KnownEnhancementProvider(
        id = EnhancementProviderId("user"),
        name = "Your models",
        description = "Models you add from files, such as those on OpenModelDB.",
        processingLocation = "On this device; images never leave it.",
        buildAvailability = EnhancementBuildAvailability.Included,
    )

    /** The preset of a model whose files' digest begins with [key], which also names its step and its package. */
    fun preset(key: String) = EnhancementPresetId("${provider.id.value}.$key")

    /** The key of an added model's [preset], or null for any other preset. */
    fun key(preset: EnhancementPresetId): String? = preset.value.removePrefix("${provider.id.value}.")
        .takeIf { it.length < preset.value.length }

    fun contribution(models: List<StoredUserUpscaler>, nets: NcnnNets): EnhancementProviderContribution {
        val steps = models.map { stored ->
            stored to KnownImageEnhancementStep(
                id = ImageEnhancementStepId(stored.model.preset.value),
                provider = provider.id,
                displayName = stored.model.description.name,
                description = stored.model.description.summary,
                scale = stored.model.description.scale,
            )
        }
        return EnhancementProviderContribution(
            provider = provider,
            steps = steps.map { it.second },
            implementations = steps.map { (stored, step) ->
                NcnnUpscalerStep(
                    catalogEntry = step,
                    models = emptyList(),
                    slot = step.id.value,
                    net = { stored.net },
                    border = stored.net.format.border,
                    nets = nets,
                )
            },
            presets = steps.map { (stored, step) ->
                EnhancementPreset(
                    id = stored.model.preset,
                    provider = provider.id,
                    naming = EnhancementPresetName(stored.model.description.name, step.description),
                    work = ImageSteps(grey = listOf(step.id), colour = listOf(step.id)),
                )
            },
            order = 1,
        )
    }
}
