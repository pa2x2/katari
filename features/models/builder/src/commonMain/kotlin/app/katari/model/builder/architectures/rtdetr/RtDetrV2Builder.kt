package app.katari.model.builder.architectures.rtdetr

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.safetensors.readSafetensors
import app.katari.model.builder.graph.BinaryOperation
import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.Projection
import app.katari.model.builder.graph.activation
import app.katari.model.builder.graph.attention
import app.katari.model.builder.graph.binary
import app.katari.model.builder.graph.convolution
import app.katari.model.builder.graph.layerNorm
import app.katari.model.builder.graph.linear
import app.katari.model.builder.graph.params
import app.katari.model.builder.tensor.FoldedConvolution
import app.katari.model.builder.tensor.Tensor
import app.katari.model.builder.tensor.foldBatchNorm
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The RT-DETR v2 detector of a Hugging Face `RTDetrV2ForObjectDetection` checkpoint (`model.safetensors` and
 * `config.json`) for a square RGB input of [inputSize] in [0, 1], `in0`. Outputs: `out0`, class logits per query,
 * and `out1`, each query's box as centre x, centre y, width and height in [0, 1]. Batch norms are folded into the
 * convolutions and each RepVGG block's 1×1 branch into its 3×3 kernel.
 */
internal fun buildRtDetrV2(checkpoint: File, config: File, inputSize: Int): NcnnGraph {
    val builder = RtDetrV2Builder(readSafetensors(checkpoint), json.decodeFromString(config.readText()), inputSize)
    builder.graph.input(INPUT)
    builder.decoder(builder.encoder(builder.backbone(INPUT)))
    return builder.graph
}

private const val INPUT = "in0"

private val json = Json { ignoreUnknownKeys = true }

internal class RtDetrV2Builder(
    private val weights: Map<String, Tensor>,
    val config: RtDetrV2Config,
    val inputSize: Int,
) {
    val graph = NcnnGraph()

    fun weight(name: String): Tensor = weights[name] ?: throw UnsupportedModelException("checkpoint without $name")

    fun hasWeight(name: String): Boolean = name in weights

    fun folded(convolution: String, norm: String, epsilon: Float): FoldedConvolution = foldBatchNorm(
        weight = weight(convolution),
        bias = null,
        gamma = weight("$norm.weight"),
        beta = weight("$norm.bias"),
        mean = weight("$norm.running_mean"),
        variance = weight("$norm.running_var"),
        epsilon = epsilon,
    )

    /** A convolution named `<prefix>.<convolution>` followed by the batch norm `<prefix>.<norm>`, folded into one. */
    fun normalizedConvolution(
        x: String,
        prefix: String,
        stride: Int = 1,
        activation: String? = null,
        convolution: String = "convolution",
        norm: String = "normalization",
        epsilon: Float = RESNET_BATCH_NORM_EPSILON,
    ): String {
        val folded = folded("$prefix.$convolution.weight", "$prefix.$norm", epsilon)
        return graph.activation(graph.convolution(x, folded.weight, folded.bias, stride), activation)
    }

    fun linear(x: String, name: String): String = graph.linear(x, weight("$name.weight"), weight("$name.bias"))

    fun mlp(x: String, name: String, layers: Int): String = (0 until layers).fold(x) { input, index ->
        val output = linear(input, "$name.layers.$index")
        if (index < layers - 1) graph.layer("ReLU", listOf(output)) else output
    }

    fun layerNorm(x: String, name: String): String =
        graph.layerNorm(x, weight("$name.weight"), weight("$name.bias"), config.layerNormEpsilon)

    fun attention(query: String, key: String, value: String, name: String, heads: Int): String {
        fun projection(part: String) = Projection(weight("$name.$part.weight"), weight("$name.$part.bias"))
        return graph.attention(
            inputs = listOf(query, key, value),
            heads = heads,
            query = projection("q_proj"),
            key = projection("k_proj"),
            value = projection("v_proj"),
            output = projection("out_proj"),
        ).single()
    }

    fun add(a: String, b: String): String = graph.binary(a, b, BinaryOperation.Add)

    /** A (channels, height, width) map as one row of [channels] per position. */
    fun toRows(x: String, channels: Int, positions: Int): String {
        val flattened = graph.layer(
            "Reshape",
            listOf(x),
            params {
                this[0] = positions
                this[1] = channels
            },
        )
        return graph.layer("Permute", listOf(flattened), params { this[0] = 1 })
    }

    private companion object {
        const val RESNET_BATCH_NORM_EPSILON = 1e-5f
    }
}
