package app.katari.enhancement.provider.ondevice.user

import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.EnhancementPresetName
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.api.preset.PlayerShaderFile
import app.katari.enhancement.api.preset.PlayerShaders
import app.katari.enhancement.api.provider.EnhancementBuildAvailability
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import app.katari.enhancement.api.step.ImageEnhancementStepId
import app.katari.enhancement.api.step.KnownImageEnhancementStep
import app.katari.enhancement.api.user.UserUpscaler
import app.katari.enhancement.api.user.UserUpscalerDescription
import app.katari.enhancement.provider.ondevice.upscaler.NcnnUpscalerStep
import app.katari.enhancement.spi.contribution.EnhancementProviderContribution
import app.katari.model.engine.nets.NcnnNets
import dev.icerock.moko.resources.desc.Raw
import dev.icerock.moko.resources.desc.Resource
import dev.icerock.moko.resources.desc.StringDesc
import tachiyomi.i18n.*

/** An added upscaler as it is kept, under [key]. */
internal data class StoredUserUpscaler(
    val model: UserUpscaler,
    val key: String,
    val content: UserUpscalerPackage.Content,
) {
    /** The upscaler under the name [synced] gives it; the rest of its description is what this device has. */
    fun named(synced: UserUpscalerDescription?): StoredUserUpscaler =
        if (synced == null) this else copy(model = model.copy(description = model.description.copy(name = synced.name)))
}

/**
 * The upscalers the user added, listed after the built-in ones, each a preset of its own: a net a step for pages, a
 * shader the player's.
 */
internal object UserUpscalerCatalog {
    val provider = KnownEnhancementProvider(
        id = EnhancementProviderId("user"),
        name = StringDesc.Resource(MR.strings.enhancement_your_upscalers),
        buildAvailability = EnhancementBuildAvailability.Included,
    )

    /** The preset of an upscaler whose files' digest begins with [key], which also names its step and its package. */
    fun preset(key: String) = EnhancementPresetId("${provider.id.value}.$key")

    /** The key of an added upscaler's [preset], or null for any other preset. */
    fun key(preset: EnhancementPresetId): String? = preset.value.removePrefix("${provider.id.value}.")
        .takeIf { it.length < preset.value.length }

    fun contribution(models: List<StoredUserUpscaler>, nets: NcnnNets): EnhancementProviderContribution {
        val steps = models.mapNotNull { stored ->
            val net = (stored.content as? UserUpscalerPackage.Content.Net)?.net ?: return@mapNotNull null
            val step = KnownImageEnhancementStep(
                id = ImageEnhancementStepId(stored.model.preset.value),
                provider = provider.id,
                scale = stored.model.description.scale,
            )
            stored.model.preset to (step to net)
        }.toMap()
        return EnhancementProviderContribution(
            provider = provider,
            steps = steps.values.map { it.first },
            implementations = steps.values.map { (step, net) ->
                NcnnUpscalerStep(
                    catalogEntry = step,
                    models = emptyList(),
                    slot = step.id.value,
                    net = { net },
                    border = net.format.border,
                    nets = nets,
                )
            },
            presets = models.map { stored ->
                EnhancementPreset(
                    id = stored.model.preset,
                    provider = provider.id,
                    naming = EnhancementPresetName(
                        displayName = StringDesc.Raw(stored.model.description.name),
                        description = StringDesc.Raw(stored.model.description.summary),
                    ),
                    work = when (val content = stored.content) {
                        is UserUpscalerPackage.Content.Net -> steps.getValue(stored.model.preset).first.id
                            .let { ImageSteps(grey = listOf(it), colour = listOf(it)) }
                        is UserUpscalerPackage.Content.Shader -> UserShaderDirectives(content.text).let {
                            PlayerShaders(
                                files = listOf(PlayerShaderFile.Text(content.text)),
                                passTextures = it.passTextures,
                                madeForScale = stored.model.description.scale.toFloat(),
                                compute = it.compute,
                            )
                        }
                    },
                )
            },
            order = 2,
        )
    }
}
