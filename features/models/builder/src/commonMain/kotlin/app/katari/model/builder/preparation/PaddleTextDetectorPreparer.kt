package app.katari.model.builder.preparation

import app.katari.model.artifacts.api.descriptor.ModelArtifactPreparation
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.builder.converters.paddle.convertPaddleModel
import app.katari.model.builder.graph.write
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import java.io.File

@Inject
@ContributesIntoSet(AppScope::class)
class PaddleTextDetectorPreparer : ModelArtifactPreparer {
    override val id: String = ID
    override val revision: Int = 1

    override fun prepare(download: (name: String) -> File, output: (name: String) -> File) {
        // Its neck's large values cancel in the head in fp16, so it runs in fp32 and keeps its weights at full precision.
        convertPaddleModel(download(PROGRAM), download(PARAMETERS))
            .write(output(GRAPH), output(WEIGHTS), halfPrecision = false)
    }

    companion object {
        const val PROGRAM = "inference.json"
        const val PARAMETERS = "inference.pdiparams"
        const val GRAPH = "model.param"
        const val WEIGHTS = "model.bin"
        private const val ID = "paddle-text-detector"

        val preparation = ModelArtifactPreparation(ID, listOf(GRAPH, WEIGHTS))
    }
}
