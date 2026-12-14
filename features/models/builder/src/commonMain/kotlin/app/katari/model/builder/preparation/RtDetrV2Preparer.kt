package app.katari.model.builder.preparation

import app.katari.model.artifacts.api.descriptor.ModelArtifactPreparation
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.builder.architectures.rtdetr.buildRtDetrV2
import app.katari.model.builder.graph.write
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import java.io.File

/** The built net takes square inputs of [INPUT_SIZE] pixels. */
@Inject
@ContributesIntoSet(AppScope::class)
class RtDetrV2Preparer : ModelArtifactPreparer {
    override val id: String = ID
    override val revision: Int = 1

    override fun prepare(download: (name: String) -> File, output: (name: String) -> File) {
        buildRtDetrV2(download(CHECKPOINT), download(CONFIG), INPUT_SIZE)
            .write(output(GRAPH), output(WEIGHTS), halfPrecision = true)
    }

    companion object {
        const val CHECKPOINT = "model.safetensors"
        const val CONFIG = "config.json"
        const val GRAPH = "model.param"
        const val WEIGHTS = "model.bin"
        const val INPUT_SIZE = 640
        private const val ID = "rt-detr-v2-640"

        val preparation = ModelArtifactPreparation(ID, listOf(GRAPH, WEIGHTS))
    }
}
