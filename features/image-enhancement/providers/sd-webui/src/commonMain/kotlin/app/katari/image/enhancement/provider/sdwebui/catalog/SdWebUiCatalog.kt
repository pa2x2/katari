package app.katari.image.enhancement.provider.sdwebui.catalog

import app.katari.image.enhancement.api.preset.ImageEnhancementPreset
import app.katari.image.enhancement.api.preset.ImageEnhancementPresetId
import app.katari.image.enhancement.api.provider.ImageEnhancementBuildAvailability
import app.katari.image.enhancement.api.provider.ImageEnhancementDisclosure
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.image.enhancement.api.provider.KnownImageEnhancementProvider
import app.katari.image.enhancement.api.step.ImageEnhancementStepId
import app.katari.image.enhancement.api.step.KnownImageEnhancementStep
import app.katari.image.enhancement.provider.sdwebui.connection.SdWebUiConnection
import app.katari.image.enhancement.provider.sdwebui.protocol.SdWebUiUpscaler
import app.katari.image.enhancement.provider.sdwebui.upscaler.SdWebUiUpscalerStep
import app.katari.image.enhancement.spi.contribution.ImageEnhancementProviderContribution
import app.katari.image.enhancement.spi.server.ImageEnhancementServerSetup
import okio.ByteString.Companion.decodeHex
import okio.ByteString.Companion.encodeUtf8
import kotlin.math.roundToInt

/** Each upscaler the server lists is a step and a preset of its own, listed after the user's own models. */
internal object SdWebUiCatalog {
    val provider = KnownImageEnhancementProvider(
        id = ImageEnhancementProviderId("sd-webui"),
        name = "Stable Diffusion WebUI",
        description = "The upscalers of a computer running Stable Diffusion WebUI or Forge.",
        processingLocation = "On your server; pages are sent to it.",
        buildAvailability = ImageEnhancementBuildAvailability.Included,
        usesNetwork = true,
    )

    /** What the user accepts before pages go to the server at [host]. */
    fun disclosure(host: String) = ImageEnhancementDisclosure(
        provider = provider.id,
        title = "Send pages to Stable Diffusion WebUI?",
        message = "Katari sends each page it upscales to $host. Whoever runs that server can see them.",
        confirmationLabel = "Allow",
    )

    fun contribution(
        upscalers: List<SdWebUiUpscaler>,
        connection: SdWebUiConnection,
        server: ImageEnhancementServerSetup,
    ): ImageEnhancementProviderContribution {
        val steps = upscalers.distinctBy { it.name }.map { upscaler ->
            // As with added models, ×4 at most; the server resizes a larger upscaler's result to it
            val scale = upscaler.scale?.roundToInt()?.coerceIn(1, LARGEST_SCALE) ?: LARGEST_SCALE
            SdWebUiUpscalerStep(
                catalogEntry = KnownImageEnhancementStep(
                    id = ImageEnhancementStepId(id(upscaler.name)),
                    provider = provider.id,
                    displayName = upscaler.name,
                    description = "×$scale",
                    scale = scale,
                ),
                upscaler = upscaler.name,
                connection = connection,
            )
        }
        return ImageEnhancementProviderContribution(
            provider = provider,
            steps = steps.map { it.catalogEntry },
            implementations = steps,
            presets = steps.map { it.catalogEntry }.map { step ->
                ImageEnhancementPreset(
                    id = ImageEnhancementPresetId(step.id.value),
                    provider = provider.id,
                    displayName = step.displayName,
                    description = step.description,
                    greySteps = listOf(step.id),
                    colourSteps = listOf(step.id),
                )
            },
            server = server,
            order = ORDER,
        )
    }

    /**
     * The id of the upscaler named [name], its preset's and its step's alike. The name, which the server knows it by,
     * is in it as hex, which ids may hold.
     */
    private fun id(name: String): String = "$idPrefix${name.encodeUtf8().hex()}"

    /** The name of the upscaler whose id [preset] is, or null when it isn't one. */
    fun upscalerName(preset: ImageEnhancementPresetId): String? = preset.value.takeIf { it.startsWith(idPrefix) }
        ?.let { runCatching { it.removePrefix(idPrefix).decodeHex().utf8() }.getOrNull() }

    private val idPrefix = "${provider.id.value}."

    private const val LARGEST_SCALE = 4

    // After the on-device models and the user's own
    private const val ORDER = 2
}
