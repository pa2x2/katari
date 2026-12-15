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

/** The models chosen by comparing candidates on manga pages and colour art. */
internal object OnDeviceEnhancementCatalog {
    val provider = KnownEnhancementProvider(
        id = EnhancementProviderId("on-device"),
        name = "On-device models",
        description = "Open models that upscale pages and clean up compression. Each model downloads once, after " +
            "you approve it.",
        processingLocation = "On this device; images never leave it.",
        buildAvailability = EnhancementBuildAvailability.Included,
    )

    val waifu2x = KnownImageEnhancementStep(
        id = ImageEnhancementStepId("on-device.waifu2x-cunet-x2"),
        provider = provider.id,
        displayName = "waifu2x",
        description = "Doubles the size and cleans up JPEG damage, closest to the original on grey and colour pages.",
        scale = 2,
    )

    val nomosUni = KnownImageEnhancementStep(
        id = ImageEnhancementStepId("on-device.nomosuni-compact-x2"),
        provider = provider.id,
        displayName = "NomosUni Compact",
        description = "Doubles the size in about half of waifu2x's time, a little softer.",
        scale = 2,
    )

    val steps = listOf(waifu2x, nomosUni)

    val presets = listOf(
        EnhancementPreset(
            id = EnhancementPresetId("on-device.waifu2x"),
            provider = provider.id,
            naming = EnhancementPresetName("waifu2x", waifu2x.description),
            work = ImageSteps(grey = listOf(waifu2x.id), colour = listOf(waifu2x.id)),
        ),
        EnhancementPreset(
            id = EnhancementPresetId("on-device.fast"),
            provider = provider.id,
            naming = EnhancementPresetName("Fast", nomosUni.description),
            work = ImageSteps(grey = listOf(nomosUni.id), colour = listOf(nomosUni.id)),
        ),
    )
}
