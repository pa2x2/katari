package app.katari.enhancement.api.provider

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.runsHere
import dev.icerock.moko.resources.StringResource

/** Why [provider] can't run in this build or on this device, or null when it runs. */
fun EnhancementCatalog.unavailableReason(provider: EnhancementProviderId): StringResource? =
    (providers.firstOrNull { it.id == provider }?.buildAvailability as? EnhancementBuildAvailability.NotIncluded)
        ?.reason

fun EnhancementCatalog.runs(preset: EnhancementPreset): Boolean =
    unavailableReason(preset.provider) == null && preset.work.runsHere
