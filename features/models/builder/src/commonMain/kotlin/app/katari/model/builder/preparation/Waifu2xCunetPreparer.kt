package app.katari.model.builder.preparation

import app.katari.model.artifacts.api.descriptor.ModelArtifactPreparation
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.builder.architectures.upscaler.UpscalerBlobs
import app.katari.model.builder.architectures.upscaler.UpscalerFiles
import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import app.katari.model.builder.architectures.upscaler.withUpscalerBlobs
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Takes waifu2x-ncnn-vulkan's ready ×2 CUNet files as they are, renaming their input and output blobs to
 * [UpscalerBlobs]'s.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class Waifu2xCunetPreparer : ModelArtifactPreparer {
    override val id: String = ID
    override val revision: Int = 1

    override fun prepare(download: (name: String) -> File, output: (name: String) -> File) {
        output(UpscalerFiles.GRAPH).writeText(withUpscalerBlobs(download(GRAPH).readText()))
        download(WEIGHTS).copyTo(output(UpscalerFiles.WEIGHTS), overwrite = true)
        output(UpscalerFiles.FORMAT).writeText(Json.encodeToString(FORMAT))
    }

    companion object {
        const val GRAPH = "cunet.param"
        const val WEIGHTS = "cunet.bin"
        private const val ID = "waifu2x-cunet-x2"

        // waifu2x-ncnn-vulkan pads each tile by 18 pixels for CUNet; odd sides lose their last pixel.
        val FORMAT =
            UpscalerFormat(scale = 2, inputChannels = 3, outputChannels = 3, sideMultiple = 2, border = 18)

        val preparation = ModelArtifactPreparation(ID, UpscalerFiles.all)
    }
}
