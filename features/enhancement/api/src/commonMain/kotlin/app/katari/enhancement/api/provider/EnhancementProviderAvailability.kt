package app.katari.enhancement.api.provider

import app.katari.enhancement.api.ImageEnhancementFeature
import app.katari.enhancement.api.preset.EnhancementPreset

/** Why [provider] can't run in this build or on this device, or null when it runs. */
fun ImageEnhancementFeature.unavailableReason(provider: EnhancementProviderId): String? =
    (providers.firstOrNull { it.id == provider }?.buildAvailability as? EnhancementBuildAvailability.NotIncluded)
        ?.reason

fun ImageEnhancementFeature.runs(preset: EnhancementPreset): Boolean = unavailableReason(preset.provider) == null
