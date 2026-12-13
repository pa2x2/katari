package app.katari.model.builder.architectures.visionencoderdecoder

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.pytorch.readPytorchCheckpoint
import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.Projection
import app.katari.model.builder.graph.layerNorm
import app.katari.model.builder.tensor.Tensor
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
    val weights = Weights(readPytorchCheckpoint(checkpoint))
    return VisionEncoderDecoderGraphs(weights.vitEncoder(parsed.encoder), weights.bertDecoderStep(parsed.decoder))
}

private val json = Json { ignoreUnknownKeys = true }

internal class Weights(private val tensors: Map<String, Tensor>) {
    operator fun get(name: String): Tensor =
        tensors[name] ?: throw UnsupportedModelException("checkpoint without $name")

    fun projection(name: String): Projection = Projection(get("$name.weight"), get("$name.bias"))
}

internal fun NcnnGraph.layerNorm(x: String, weights: Weights, name: String, epsilon: Float): String =
    layerNorm(x, weights["$name.weight"], weights["$name.bias"], epsilon)
