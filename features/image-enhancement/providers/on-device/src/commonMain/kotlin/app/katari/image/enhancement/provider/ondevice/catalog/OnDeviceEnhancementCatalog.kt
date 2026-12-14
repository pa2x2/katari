package app.katari.image.enhancement.provider.ondevice.catalog

import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.ImageEnhancementBuildAvailability
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider
import app.katari.image.enhancement.api.step.ImageEnhancementStepId
import app.katari.image.enhancement.api.step.KnownImageEnhancementStep

/** The models chosen by comparing candidates on manga pages and colour art. */
internal object OnDeviceEnhancementCatalog {
    val provider = KnownImageEnhancementProvider(
        id = ImageEnhancementProviderId("on-device"),
        name = "On-device models",
        description = "Open models that upscale pages and clean up compression. Each model downloads once, after " +
            "you approve it.",
        processingLocation = "On this device; images never leave it.",
        buildAvailability = ImageEnhancementBuildAvailability.Included,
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
        ImageEnhancementPreset(
            id = ImageEnhancementPresetId("on-device.waifu2x"),
            provider = provider.id,
            displayName = "waifu2x",
            description = waifu2x.description,
            greySteps = listOf(waifu2x.id),
            colourSteps = listOf(waifu2x.id),
        ),
        ImageEnhancementPreset(
            id = ImageEnhancementPresetId("on-device.fast"),
            provider = provider.id,
            displayName = "Fast",
            description = nomosUni.description,
            greySteps = listOf(nomosUni.id),
            colourSteps = listOf(nomosUni.id),
        ),
    )
}
