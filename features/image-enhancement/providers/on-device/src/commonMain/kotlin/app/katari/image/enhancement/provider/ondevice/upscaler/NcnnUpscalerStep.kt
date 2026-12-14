package app.katari.image.enhancement.provider.ondevice.upscaler

import app.katari.image.enhancement.api.step.KnownImageEnhancementStep
import app.katari.image.enhancement.spi.step.ImageEnhancementStep
import app.katari.image.enhancement.spi.step.ImageEnhancementStepAvailability
import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor
import app.katari.model.artifacts.api.state.InstalledModelArtifacts
import app.katari.model.builder.architectures.upscaler.UpscalerBlobs
import app.katari.model.builder.architectures.upscaler.UpscalerFiles
import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import app.katari.model.engine.ncnn.NcnnModel
import app.katari.model.engine.nets.NcnnNets
import app.katari.model.image.ArgbPixels
import app.katari.model.image.cropped
import kotlinx.serialization.json.Json

/**
 * Runs an upscaler whose preparer wrote [UpscalerFiles], reading [border] pixels on each side of its input that it
 * writes no output for.
 */
internal class NcnnUpscalerStep(
    override val catalogEntry: KnownImageEnhancementStep,
    private val model: ModelArtifactDescriptor,
    private val border: Int,
    private val nets: NcnnNets,
) : ImageEnhancementStep {
    override val models: List<ModelArtifactDescriptor> = listOf(model)
    override val margin: Int = border + CONTEXT

    override suspend fun inspectDevice() = ImageEnhancementStepAvailability.Available

    override suspend fun enhance(tile: ArgbPixels, models: InstalledModelArtifacts): ArgbPixels {
        val installed = models[model]
        val format = Json.decodeFromString(UpscalerFormat.serializer(), installed.file(UpscalerFiles.FORMAT).readText())
        check(format.scale == catalogEntry.scale && format.border == border) {
            "${model.id.value} is not the ×${catalogEntry.scale} net with a $border px border its step expects"
        }
        val input = tile.paddedToMultiple(format.sideMultiple)
        val net = NcnnModel(
            graph = installed.file(UpscalerFiles.GRAPH),
            weights = installed.file(UpscalerFiles.WEIGHTS),
            halfPrecision = true,
        )
        val output = nets.lease(model.id.value, net).use { lease ->
            lease.net.extract { extractor ->
                extractor.input(UpscalerBlobs.IMAGE, input.planes(), intArrayOf(3, input.height, input.width))
                extractor.extract(UpscalerBlobs.UPSCALED).use { it.floats() }
            }
        }
        val scale = format.scale
        val outputWidth = (input.width - 2 * border) * scale
        val outputHeight = (input.height - 2 * border) * scale
        return pixels(output, outputWidth, outputHeight).cropped(
            left = CONTEXT * scale,
            top = CONTEXT * scale,
            width = (tile.width - 2 * margin) * scale,
            height = (tile.height - 2 * margin) * scale,
        )
    }

    private companion object {
        /**
         * Pixels each output pixel depends on beyond the net's own border, so tiles meet without seams. Real-ESRGAN's
         * tiled inference pads its tiles by 10.
         */
        const val CONTEXT = 16
    }
}
