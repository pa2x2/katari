package app.katari.image.enhancement.provider.sdwebui.catalog

import app.katari.image.enhancement.api.provider.ImageEnhancementBuildAvailability
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider

internal object SdWebUiCatalog {
    val provider = KnownImageEnhancementProvider(
        id = ImageEnhancementProviderId("sd-webui"),
        name = "Stable Diffusion WebUI",
        description = "The upscalers of a computer running Stable Diffusion WebUI or Forge.",
        processingLocation = "On your server; pages are sent to it.",
        buildAvailability = ImageEnhancementBuildAvailability.Included,
        usesNetwork = true,
    )
}
