package app.katari.model.builder.preparation

import app.katari.model.artifacts.api.descriptor.ModelArtifactPreparation
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.builder.converters.paddle.convertPaddleModel
import app.katari.model.builder.formats.paddle.readPaddleCharacters
import app.katari.model.builder.graph.write
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import java.io.File

/**
 * Builds a PaddleOCR text line recogniser from its upstream inference program, and writes its characters one per line
 * in the order of the net's classes after the CTC blank.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class PaddleTextRecognizerPreparer : ModelArtifactPreparer {
    override val id: String = ID
    override val revision: Int = 1

    override fun prepare(download: (name: String) -> File, output: (name: String) -> File) {
        convertPaddleModel(download(PROGRAM), download(PARAMETERS))
            .write(output(GRAPH), output(WEIGHTS), halfPrecision = true)
        output(CHARACTERS).writeText(readPaddleCharacters(download(SETTINGS)).joinToString("\n"))
    }

    companion object {
        const val PROGRAM = "inference.json"
        const val PARAMETERS = "inference.pdiparams"
        const val SETTINGS = "inference.yml"
        const val GRAPH = "model.param"
        const val WEIGHTS = "model.bin"
        const val CHARACTERS = "characters.txt"
        private const val ID = "paddle-text-recognizer"

        val preparation = ModelArtifactPreparation(ID, listOf(GRAPH, WEIGHTS, CHARACTERS))
    }
}
