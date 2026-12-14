package app.katari.model.builder.architectures.visionencoderdecoder

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.architectures.CheckpointWeights
import app.katari.model.builder.formats.pytorch.readPytorchCheckpoint
import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.layerNorm
import kotlinx.serialization.json.Json
import java.io.File

internal class VisionEncoderDecoderGraphs(val encoder: NcnnGraph, val decoder: NcnnGraph)

/**
 * The graphs of a Hugging Face `VisionEncoderDecoderModel` with a ViT encoder and a BERT decoder
 * (`pytorch_model.bin` and `config.json`), as manga-ocr publishes it. See [vitEncoder] and [bertDecoderStep] for
 * their inputs and outputs.
 */
internal fun buildVisionEncoderDecoder(checkpoint: File, config: File): VisionEncoderDecoderGraphs {
    val parsed = json.decodeFromString<VisionEncoderDecoderConfig>(config.readText())
    listOf(parsed.encoder, parsed.decoder).forEach {
        if (it.activation != "gelu") throw UnsupportedModelException("${it.activation} activation")
    }
    val weights = CheckpointWeights(readPytorchCheckpoint(checkpoint))
    return VisionEncoderDecoderGraphs(weights.vitEncoder(parsed.encoder), weights.bertDecoderStep(parsed.decoder))
}

private val json = Json { ignoreUnknownKeys = true }

internal fun NcnnGraph.layerNorm(x: String, weights: CheckpointWeights, name: String, epsilon: Float): String =
    layerNorm(x, weights["$name.weight"], weights["$name.bias"], epsilon)
