package app.katari.model.builder.architectures.visionencoderdecoder

import app.katari.model.builder.architectures.CheckpointWeights
import app.katari.model.builder.graph.BinaryOperation
import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.NcnnWeight
import app.katari.model.builder.graph.attention
import app.katari.model.builder.graph.binary
import app.katari.model.builder.graph.concat
import app.katari.model.builder.graph.convolution
import app.katari.model.builder.graph.gelu
import app.katari.model.builder.graph.linear
import app.katari.model.builder.graph.params
import app.katari.model.builder.tensor.row

/** The ViT encoder, reading [VisionEncoderDecoderBlobs.IMAGE] and writing [VisionEncoderDecoderBlobs.ENCODED]. */
internal fun CheckpointWeights.vitEncoder(config: TransformerConfig): NcnnGraph {
    val graph = NcnnGraph()
    val epsilon = config.layerNormEpsilon
    graph.input(VisionEncoderDecoderBlobs.IMAGE)
    val patches = projection("encoder.embeddings.patch_embeddings.projection")
    val grid = config.imageSize / config.patchSize
    var x = graph.convolution(
        VisionEncoderDecoderBlobs.IMAGE,
        patches.weight,
        patches.bias,
        stride = config.patchSize,
        padding = 0,
    )
    x = graph.layer(
        "Reshape",
        listOf(x),
        params {
            this[0] = grid * grid
            this[1] = config.hiddenSize
        },
    )
    x = graph.layer("Permute", listOf(x), params { this[0] = 1 })
    x = graph.concat(listOf(graph.memory(this["encoder.embeddings.cls_token"].row(0)), x))
    x = graph.binary(x, graph.memory(this["encoder.embeddings.position_embeddings"].row(0)), BinaryOperation.Add)
    repeat(config.layers) { index ->
        val name = "encoder.encoder.layer.$index"
        val normalized = graph.layerNorm(x, this, "$name.layernorm_before", epsilon)
        val attended = graph.attention(
            inputs = listOf(normalized),
            heads = config.heads,
            query = projection("$name.attention.attention.query"),
            key = projection("$name.attention.attention.key"),
            value = projection("$name.attention.attention.value"),
            output = projection("$name.attention.output.dense"),
        ).single()
        x = graph.binary(x, attended, BinaryOperation.Add)
        val hidden = graph.layerNorm(x, this, "$name.layernorm_after", epsilon)
        val feedForward = graph.linear(
            graph.gelu(graph.linear(hidden, projection("$name.intermediate.dense"))),
            projection("$name.output.dense"),
        )
        x = graph.binary(x, feedForward, BinaryOperation.Add)
    }
    val final = projection("encoder.layernorm")
    graph.add(
        "LayerNorm",
        listOf(x),
        params {
            this[0] = config.hiddenSize
            this[1] = epsilon
            this[2] = 1
        },
        listOf(NcnnWeight(final.weight, false), NcnnWeight(final.bias, false)),
        listOf(VisionEncoderDecoderBlobs.ENCODED),
    )
    return graph
}
