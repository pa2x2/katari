package app.katari.image.enhancement.api.provider

import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.image.enhancement.api.preset.ImageEnhancementPreset

/** Why [provider] can't run in this build or on this device, or null when it runs. */
fun ImageEnhancementFeature.unavailableReason(provider: ImageEnhancementProviderId): String? =
    (providers.firstOrNull { it.id == provider }?.buildAvailability as? ImageEnhancementBuildAvailability.NotIncluded)
        ?.reason

fun ImageEnhancementFeature.runs(preset: ImageEnhancementPreset): Boolean = unavailableReason(preset.provider) == null
