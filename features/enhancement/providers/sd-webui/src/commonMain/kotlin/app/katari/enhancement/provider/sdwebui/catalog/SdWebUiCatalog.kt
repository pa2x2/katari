package app.katari.enhancement.provider.sdwebui.catalog

import app.katari.enhancement.api.preset.EnhancementPreset
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.preset.EnhancementPresetName
import app.katari.enhancement.api.preset.ImageSteps
import app.katari.enhancement.api.provider.EnhancementBuildAvailability
import app.katari.enhancement.api.provider.EnhancementDisclosure
import app.katari.enhancement.api.provider.EnhancementProviderId
import app.katari.enhancement.api.provider.KnownEnhancementProvider
import app.katari.enhancement.api.step.ImageEnhancementStepId
import app.katari.enhancement.api.step.KnownImageEnhancementStep
import app.katari.enhancement.provider.sdwebui.connection.SdWebUiConnection
import app.katari.enhancement.provider.sdwebui.protocol.SdWebUiUpscaler
import app.katari.enhancement.provider.sdwebui.upscaler.SdWebUiUpscalerStep
import app.katari.enhancement.spi.contribution.EnhancementProviderContribution
import app.katari.enhancement.spi.server.ImageEnhancementServerSetup
import dev.icerock.moko.resources.desc.Raw
import dev.icerock.moko.resources.desc.ResourceFormatted
import dev.icerock.moko.resources.desc.StringDesc
import okio.ByteString.Companion.decodeHex
import okio.ByteString.Companion.encodeUtf8
import tachiyomi.i18n.*
import kotlin.math.roundToInt

/** Each upscaler the server lists is a step and a preset of its own, listed after the user's own models. */
internal object SdWebUiCatalog {
    val provider = KnownEnhancementProvider(
        id = EnhancementProviderId("sd-webui"),
        name = StringDesc.Raw(NAME),
        buildAvailability = EnhancementBuildAvailability.Included,
        usesNetwork = true,
    )

    /** What the user accepts before pages go to the server at [host]. */
    fun disclosure(host: String) = EnhancementDisclosure(
        provider = provider.id,
        title = StringDesc.ResourceFormatted(MR.strings.image_enhancement_server_consent_title, NAME),
        message = StringDesc.ResourceFormatted(MR.strings.image_enhancement_server_consent, host),
    )

    fun contribution(
        upscalers: List<SdWebUiUpscaler>,
        connection: SdWebUiConnection,
        server: ImageEnhancementServerSetup,
    ): EnhancementProviderContribution {
        val upscalerSteps = upscalers.distinctBy { it.name }.map { upscaler ->
            // As with added models, ×4 at most; the server resizes a larger upscaler's result to it
            val scale = upscaler.scale?.roundToInt()?.coerceIn(1, LARGEST_SCALE) ?: LARGEST_SCALE
            SdWebUiUpscalerStep(
                catalogEntry = KnownImageEnhancementStep(
                    id = ImageEnhancementStepId(id(upscaler.name)),
                    provider = provider.id,
                    scale = scale,
                ),
                upscaler = upscaler.name,
                connection = connection,
            )
        }
        return EnhancementProviderContribution(
            provider = provider,
            steps = upscalerSteps.map { it.catalogEntry },
            implementations = upscalerSteps,
            presets = upscalerSteps.map { upscalerStep ->
                val step = upscalerStep.catalogEntry
                EnhancementPreset(
                    id = EnhancementPresetId(step.id.value),
                    provider = provider.id,
                    naming = EnhancementPresetName(
                        displayName = StringDesc.Raw(upscalerStep.upscaler),
                        description = StringDesc.Raw("×${step.scale}"),
                    ),
                    work = ImageSteps(grey = listOf(step.id), colour = listOf(step.id)),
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
    fun upscalerName(preset: EnhancementPresetId): String? = preset.value.takeIf { it.startsWith(idPrefix) }
        ?.let { runCatching { it.removePrefix(idPrefix).decodeHex().utf8() }.getOrNull() }

    private val idPrefix = "${provider.id.value}."

    private const val NAME = "Stable Diffusion WebUI"
    private const val LARGEST_SCALE = 4

    // After the on-device models and the user's own
    private const val ORDER = 3
}
