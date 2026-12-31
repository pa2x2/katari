package app.katari.enhancement.provider.ondevice.catalog

import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.EnhancementPresetName
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.api.provider.EnhancementBuildAvailability
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import app.katari.enhancement.api.step.ImageEnhancementStepId
import app.katari.enhancement.api.step.KnownImageEnhancementStep
import dev.icerock.moko.resources.desc.Raw
import dev.icerock.moko.resources.desc.Resource
import dev.icerock.moko.resources.desc.StringDesc
import tachiyomi.i18n.*

/** The models chosen by comparing candidates on manga pages and colour art. */
internal object OnDeviceEnhancementCatalog {
    val provider = KnownEnhancementProvider(
        id = EnhancementProviderId("on-device"),
        name = StringDesc.Resource(MR.strings.on_device_models),
        buildAvailability = EnhancementBuildAvailability.Included,
    )

    val waifu2x = KnownImageEnhancementStep(
        id = ImageEnhancementStepId("on-device.waifu2x-cunet-x2"),
        provider = provider.id,
        scale = 2,
    )

    val nomosUni = KnownImageEnhancementStep(
        id = ImageEnhancementStepId("on-device.nomosuni-compact-x2"),
        provider = provider.id,
        scale = 2,
    )

    val steps = listOf(waifu2x, nomosUni)

    val presets = listOf(
        EnhancementPreset(
            id = EnhancementPresetId("on-device.waifu2x"),
            provider = provider.id,
            naming = EnhancementPresetName(
                displayName = StringDesc.Raw("waifu2x"),
                description = StringDesc.Resource(MR.strings.upscaler_waifu2x_description),
            ),
            work = ImageSteps(grey = listOf(waifu2x.id), colour = listOf(waifu2x.id)),
        ),
        EnhancementPreset(
            id = EnhancementPresetId("on-device.fast"),
            provider = provider.id,
            naming = EnhancementPresetName(
                displayName = StringDesc.Resource(MR.strings.upscaler_fast),
                description = StringDesc.Resource(MR.strings.upscaler_fast_description),
            ),
            work = ImageSteps(grey = listOf(nomosUni.id), colour = listOf(nomosUni.id)),
        ),
    )
}
