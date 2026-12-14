package app.katari.model.builder.preparation

import app.katari.model.artifacts.api.descriptor.ModelArtifactPreparation
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.builder.architectures.upscaler.UpscalerFiles
import app.katari.model.builder.architectures.upscaler.buildUpscaler
import app.katari.model.builder.graph.write
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.json.Json
import java.io.File

/** Builds an ESRGAN, Compact or SPAN upscaler from a PyTorch or safetensors checkpoint, told apart by its tensors. */
@Inject
@ContributesIntoSet(AppScope::class)
class UpscalerPreparer : ModelArtifactPreparer {
    override val id: String = ID
    override val revision: Int = 1

    override fun prepare(download: (name: String) -> File, output: (name: String) -> File) {
        val upscaler = buildUpscaler(download(CHECKPOINT))
        upscaler.graph.write(output(UpscalerFiles.GRAPH), output(UpscalerFiles.WEIGHTS), halfPrecision = true)
        output(UpscalerFiles.FORMAT).writeText(Json.encodeToString(upscaler.format))
    }

    companion object {
        const val CHECKPOINT = "checkpoint"
        private const val ID = "upscaler"

        val preparation = ModelArtifactPreparation(ID, UpscalerFiles.all)
    }
}
