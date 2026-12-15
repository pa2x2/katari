package app.katari.model.builder.preparation

import app.katari.model.artifacts.api.descriptor.ModelArtifactPreparation
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.builder.architectures.upscaler.UpscalerFiles
import app.katari.model.builder.architectures.upscaler.buildCheckpointUpscaler
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import java.io.File

/** Builds an ESRGAN, Compact or SPAN upscaler from a PyTorch or safetensors checkpoint, told apart by its tensors. */
@Inject
@ContributesIntoSet(AppScope::class)
class UpscalerPreparer : ModelArtifactPreparer {
    override val id: String = ID
    override val revision: Int = 1

    override fun prepare(download: (name: String) -> File, output: (name: String) -> File) {
        val _ = buildCheckpointUpscaler(download(CHECKPOINT), output)
    }

    companion object {
        const val CHECKPOINT = "checkpoint"
        private const val ID = "upscaler"

        val preparation = ModelArtifactPreparation(ID, UpscalerFiles.all)
    }
}
