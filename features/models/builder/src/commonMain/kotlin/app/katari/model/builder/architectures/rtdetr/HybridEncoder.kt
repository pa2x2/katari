package app.katari.model.builder.architectures.rtdetr

import app.katari.model.builder.graph.activation
import app.katari.model.builder.graph.convolution
import app.katari.model.builder.graph.params
import app.katari.model.builder.tensor.Tensor
import app.katari.model.builder.tensor.plus
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

internal class EncodedLevels(val maps: List<String>, val sides: List<Int>)

/**
 * The hybrid encoder: projected backbone maps, a transformer layer over the configured levels, then the top-down
 * (FPN) and bottom-up (PAN) paths of CSP-RepVGG blocks. Maps are returned shallowest first, with their side lengths.
 */
internal fun RtDetrV2Builder.encoder(features: List<String>): EncodedLevels {
    val size = config.encoderHiddenSize
    val maps = features.mapIndexed { index, feature ->
        normalizedConvolution(
            feature,
            "model.encoder_input_proj.$index",
            convolution = "0",
            norm = "1",
            epsilon = config.batchNormEpsilon,
        )
    }.toMutableList()
    val sides = config.featureStrides.map { inputSize / it }
    config.encodedLevels.forEachIndexed { encoderIndex, level ->
        val side = sides[level]
        var x = toRows(maps[level], size, side * side)
        repeat(config.encoderLayers) { layer ->
            val name = "model.encoder.encoder.$encoderIndex.layers.$layer"
            val queryKey = add(x, graph.memory(positionEmbedding(side)))
            x =
                layerNorm(
                    add(x, attention(queryKey, queryKey, x, "$name.self_attn", config.encoderHeads)),
                    "$name.self_attn_layer_norm",
                )
            val feedForward = linear(graph.activation(linear(x, "$name.fc1"), config.encoderActivation), "$name.fc2")
            x = layerNorm(add(x, feedForward), "$name.final_layer_norm")
        }
        val channelsFirst = graph.layer("Permute", listOf(x), params { this[0] = 1 })
        maps[level] = graph.layer(
            "Reshape",
            listOf(channelsFirst),
            params {
                this[0] = side
                this[1] = side
                this[2] = size
            },
        )
    }
    val topDown = mutableListOf(maps.last())
    for (index in 0 until maps.lastIndex) {
        val lateral =
            encoderConvolution(topDown.last(), "model.encoder.lateral_convs.$index", activation = config.activation)
        topDown[topDown.lastIndex] = lateral
        val upsampled = graph.layer(
            "Interp",
            listOf(lateral),
            params {
                this[0] = 1
                this[1] = 2f
                this[2] = 2f
            },
        )
        topDown += cspRepBlock(concat(upsampled, maps[maps.lastIndex - 1 - index]), "model.encoder.fpn_blocks.$index")
    }
    topDown.reverse()
    val bottomUp = mutableListOf(topDown.first())
    for (index in 0 until maps.lastIndex) {
        val downsampled = encoderConvolution(
            bottomUp.last(),
            "model.encoder.downsample_convs.$index",
            stride = 2,
            activation = config.activation,
        )
        bottomUp += cspRepBlock(concat(downsampled, topDown[index + 1]), "model.encoder.pan_blocks.$index")
    }
    return EncodedLevels(bottomUp, sides)
}

private fun RtDetrV2Builder.encoderConvolution(x: String, name: String, stride: Int = 1, activation: String? = null) =
    normalizedConvolution(
        x,
        name,
        stride,
        activation,
        convolution = "conv",
        norm = "norm",
        epsilon = config.batchNormEpsilon,
    )

private fun RtDetrV2Builder.concat(a: String, b: String): String =
    graph.layer("Concat", listOf(a, b), params { this[0] = 0 })

/** Each RepVGG bottleneck's 1×1 branch is added to the centre of its 3×3 kernel: one convolution instead of two. */
private fun RtDetrV2Builder.cspRepBlock(x: String, name: String): String {
    var y = encoderConvolution(x, "$name.conv1", activation = config.activation)
    var index = 0
    while (hasWeight("$name.bottlenecks.$index.conv1.conv.weight")) {
        val bottleneck = "$name.bottlenecks.$index"
        val square = folded("$bottleneck.conv1.conv.weight", "$bottleneck.conv1.norm", config.batchNormEpsilon)
        val point = folded("$bottleneck.conv2.conv.weight", "$bottleneck.conv2.norm", config.batchNormEpsilon)
        y =
            graph.activation(
                graph.convolution(y, withCentre(square.weight, point.weight), square.bias + point.bias),
                config.activation,
            )
        index++
    }
    return add(y, encoderConvolution(x, "$name.conv2", activation = config.activation))
}

private fun withCentre(kernel: Tensor, point: Tensor): Tensor = Tensor(kernel.shape) {
    val (outputs, inputs, height, width) = kernel.shape
    val values = kernel.values()
    val centres = point.values()
    for (channel in 0 until outputs * inputs) {
        values[(channel * height + height / 2) * width + width / 2] +=
            centres[channel]
    }
    values
}

/** The 2-D sine-cosine table of an RT-DETR encoder layer, one row per position of a [side] × [side] map. */
private fun RtDetrV2Builder.positionEmbedding(side: Int): Tensor {
    val quarter = config.encoderHiddenSize / 4
    val frequencies = DoubleArray(quarter) { 1.0 / config.positionalEncodingTemperature.pow(it.toDouble() / quarter) }
    val values = FloatArray(side * side * quarter * 4)
    for (y in 0 until side) {
        for (x in 0 until side) {
            val row = (y * side + x) * quarter * 4
            for (index in 0 until quarter) {
                val vertical = y * frequencies[index]
                val horizontal = x * frequencies[index]
                values[row + index] = sin(vertical).toFloat()
                values[row + quarter + index] = cos(vertical).toFloat()
                values[row + 2 * quarter + index] = sin(horizontal).toFloat()
                values[row + 3 * quarter + index] = cos(horizontal).toFloat()
            }
        }
    }
    return Tensor.of(listOf(side * side, quarter * 4), values)
}
