package app.katari.image.enhancement.provider.sdwebui.upscaler

import androidx.compose.ui.unit.IntRect
import app.katari.core.image.argbPixels
import app.katari.core.image.decode.ImageRegionDecoder
import app.katari.core.image.encode.writeLossless
import app.katari.core.image.pixelHeight
import app.katari.core.image.pixelWidth
import app.katari.core.image.release
import app.katari.image.enhancement.api.step.KnownImageEnhancementStep
import app.katari.image.enhancement.provider.sdwebui.catalog.SdWebUiCatalog
import app.katari.image.enhancement.provider.sdwebui.connection.SdWebUiConnection
import app.katari.image.enhancement.spi.server.ImageEnhancementServerUnreachable
import app.katari.image.enhancement.spi.step.ImageEnhancementStep
import app.katari.image.enhancement.spi.step.ImageEnhancementStepAvailability
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.InstalledModelArtifacts
import app.katari.model.image.ArgbPixels
import app.katari.model.image.cropped
import app.katari.translation.provider.server.call.ServerCallException
import app.katari.translation.provider.server.call.ServerCallFailure
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Upscales each tile on the server with its [upscaler], sending and receiving it as PNG. */
internal class SdWebUiUpscalerStep(
    override val catalogEntry: KnownImageEnhancementStep,
    private val upscaler: String,
    private val connection: SdWebUiConnection,
) : ImageEnhancementStep {
    override val models: List<ModelArtifactDescriptor> = emptyList()

    // The server upscales each tile alone, so tiles carry the pixels around them that their edges depend on
    override val margin: Int = CONTEXT

    override suspend fun inspectDevice(): ImageEnhancementStepAvailability {
        val configuration = connection.configuration
        val endpoint = configuration.endpoint?.takeIf { configuration.isInitiallyVerified }
            ?: return ImageEnhancementStepAvailability.ConfigurationRequired(
                "Stable Diffusion WebUI isn't set up on this device",
            )
        if (!configuration.disclosureAccepted) {
            return ImageEnhancementStepAvailability.DisclosureRequired(SdWebUiCatalog.disclosure(endpoint.host))
        }
        return ImageEnhancementStepAvailability.Available
    }

    override suspend fun enhance(tile: ArgbPixels, models: InstalledModelArtifacts): ArgbPixels {
        val configuration = connection.configuration
        val endpoint = checkNotNull(configuration.endpoint) { "Stable Diffusion WebUI isn't set up on this device" }
        val scale = catalogEntry.scale
        val png = ByteArrayOutputStream().also { writeLossless(tile.width, tile.height, tile.values, it) }.toByteArray()
        val answer = try {
            connection.client(endpoint, configuration.apiKey).upscale(png, upscaler, scale)
        } catch (error: ServerCallException) {
            if (error.failure == ServerCallFailure.Connection) throw ImageEnhancementServerUnreachable(error)
            throw error
        }
        val upscaled = decode(answer)
        if (upscaled.width != tile.width * scale || upscaled.height != tile.height * scale) {
            throw ServerCallException(ServerCallFailure.InvalidAnswer)
        }
        return upscaled.cropped(
            left = margin * scale,
            top = margin * scale,
            width = (tile.width - 2 * margin) * scale,
            height = (tile.height - 2 * margin) * scale,
        )
    }

    private fun decode(image: ByteArray): ArgbPixels {
        val decoder = ImageRegionDecoder.open(ByteArrayInputStream(image))
            ?: throw ServerCallException(ServerCallFailure.InvalidAnswer)
        val bitmap = decoder.use { it.decode(IntRect(0, 0, it.width, it.height), sampleSize = 1) }
            ?: throw ServerCallException(ServerCallFailure.InvalidAnswer)
        return try {
            ArgbPixels(bitmap.pixelWidth, bitmap.pixelHeight, bitmap.argbPixels())
        } finally {
            bitmap.release()
        }
    }

    private companion object {
        /** As the on-device upscalers read around their tiles; Real-ESRGAN's tiled inference pads its tiles by 10. */
        const val CONTEXT = 16
    }
}
