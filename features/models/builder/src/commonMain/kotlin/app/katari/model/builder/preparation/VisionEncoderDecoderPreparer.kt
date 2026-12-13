package app.katari.model.builder.preparation

import app.katari.model.artifacts.api.descriptor.ModelArtifactPreparation
import app.katari.model.artifacts.api.preparation.ModelArtifactPreparer
import app.katari.model.builder.architectures.visionencoderdecoder.buildVisionEncoderDecoder
import app.katari.model.builder.graph.write
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import java.io.File

/**
 * Builds a ViT encoder and a BERT decoder step from a Hugging Face vision encoder-decoder checkpoint. The tokenizer's
 * vocabulary is kept as it is, since the downloads go once the model is prepared.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class VisionEncoderDecoderPreparer : ModelArtifactPreparer {
    override val id: String = ID
    override val revision: Int = 1

    override fun prepare(download: (name: String) -> File, output: (name: String) -> File) {
        val graphs = buildVisionEncoderDecoder(download(CHECKPOINT), download(CONFIG))
        graphs.encoder.write(output(ENCODER_GRAPH), output(ENCODER_WEIGHTS), halfPrecision = true)
        graphs.decoder.write(output(DECODER_GRAPH), output(DECODER_WEIGHTS), halfPrecision = true)
        download(VOCABULARY).copyTo(output(VOCABULARY))
    }

    companion object {
        const val CHECKPOINT = "pytorch_model.bin"
        const val CONFIG = "config.json"
        const val VOCABULARY = "vocab.txt"
        const val ENCODER_GRAPH = "encoder.param"
        const val ENCODER_WEIGHTS = "encoder.bin"
        const val DECODER_GRAPH = "decoder.param"
        const val DECODER_WEIGHTS = "decoder.bin"
        private const val ID = "vision-encoder-decoder"

        val preparation = ModelArtifactPreparation(
            ID,
            listOf(ENCODER_GRAPH, ENCODER_WEIGHTS, DECODER_GRAPH, DECODER_WEIGHTS, VOCABULARY),
        )
    }
}
