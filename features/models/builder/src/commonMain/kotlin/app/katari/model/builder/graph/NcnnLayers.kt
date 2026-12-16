package app.katari.model.builder.graph

import app.katari.model.builder.tensor.Tensor

internal enum class BinaryOperation(val code: Int) {
    Add(0),
    Subtract(1),
    Multiply(2),
    Divide(3),
    ReverseSubtract(7),
    ReverseDivide(8),
}

/** A torch-style projection: [weight] is laid out output first. */
internal class Projection(val weight: Tensor, val bias: Tensor)

internal fun NcnnGraph.linear(x: String, weight: Tensor, bias: Tensor? = null): String {
    val (outputs, inputs) = weight.shape
    val weights = listOfNotNull(NcnnWeight(weight, true), bias?.let { NcnnWeight(it, true) })
    return layer("Gemm", listOf(x), gemmParams(outputs, inputs, bias != null), weights)
}

internal fun NcnnGraph.linear(x: String, projection: Projection): String = linear(x, projection.weight, projection.bias)

/** ncnn `Gemm` for x × weightᵀ (+ bias per output) with a constant weight [outputs] × [inputs]. */
internal fun gemmParams(outputs: Int, inputs: Int, bias: Boolean): NcnnParams = params {
    this[2] = 0
    this[3] = 1
    this[4] = 0
    this[5] = 1
    this[6] = if (bias) 1 else 0
    this[7] = 0
    this[8] = outputs
    this[9] = inputs
    if (bias) this[10] = 4
}

internal fun NcnnGraph.layerNorm(x: String, weight: Tensor, bias: Tensor, epsilon: Float): String = layer(
    "LayerNorm",
    listOf(x),
    params {
        this[0] = weight.size
        this[1] = epsilon
        this[2] = 1
    },
    listOf(NcnnWeight(weight, false), NcnnWeight(bias, false)),
)

internal fun NcnnGraph.gelu(x: String): String = layer("GELU", listOf(x), params { this[0] = 0 })

/** A square-kernel convolution with "same" padding unless [padding] is given; [weight] is [out, in, k, k]. */
internal fun NcnnGraph.convolution(
    x: String,
    weight: Tensor,
    bias: Tensor?,
    stride: Int = 1,
    padding: Int? = null,
): String {
    val kernel = weight.shape[2]
    val weights = listOfNotNull(NcnnWeight(weight, true), bias?.let { NcnnWeight(it, false) })
    return layer(
        "Convolution",
        listOf(x),
        params {
            this[0] = weight.shape[0]
            this[1] = kernel
            this[3] = stride
            this[4] = padding ?: ((kernel - 1) / 2)
            this[5] = if (bias != null) 1 else 0
            this[6] = weight.size
        },
        weights,
    )
}

/** [name] as model configs spell it; null leaves [x] as it is. */
internal fun NcnnGraph.activation(x: String, name: String?): String = when (name) {
    null -> x
    "relu" -> layer("ReLU", listOf(x))
    "silu" -> layer("Swish", listOf(x))
    "gelu" -> gelu(x)
    "sigmoid" -> layer("Sigmoid", listOf(x))
    else -> throw IllegalArgumentException("activation $name")
}

internal fun NcnnGraph.leakyRelu(x: String, slope: Float): String = layer("ReLU", listOf(x), params { this[0] = slope })

/** [slopes] holds one slope per channel, or a single one for every channel. */
internal fun NcnnGraph.prelu(x: String, slopes: Tensor): String =
    layer("PReLU", listOf(x), params { this[0] = slopes.size }, listOf(NcnnWeight(slopes, false)))

/** Joins [inputs] along their outermost dimension, the channels of an image. */
internal fun NcnnGraph.concat(inputs: List<String>): String = layer("Concat", inputs, params { this[0] = 0 })

internal fun NcnnGraph.nearestUpscale(x: String, factor: Int): String = layer(
    "Interp",
    listOf(x),
    params {
        this[0] = 1
        this[1] = factor.toFloat()
        this[2] = factor.toFloat()
    },
)

/** torch's `pixel_shuffle`: each run of [factor]² channels becomes one channel [factor] times as wide and high. */
internal fun NcnnGraph.pixelShuffle(x: String, factor: Int): String =
    layer("PixelShuffle", listOf(x), params { this[0] = factor })

/** torch's `pixel_unshuffle`, the reverse of [pixelShuffle]. */
internal fun NcnnGraph.pixelUnshuffle(x: String, factor: Int): String =
    layer("Reorg", listOf(x), params { this[0] = factor })

internal fun NcnnGraph.scalar(x: String, operation: BinaryOperation, value: Float): String = layer(
    "BinaryOp",
    listOf(x),
    params {
        this[0] = operation.code
        this[1] = 1
        this[2] = value
    },
)

internal fun NcnnGraph.binary(a: String, b: String, operation: BinaryOperation): String =
    layer("BinaryOp", listOf(a, b), params { this[0] = operation.code })

/**
 * ncnn `MultiHeadAttention`. [inputs] are the query, then the key/value source when it differs, then the key and
 * value caches when [cache] is set; [outputs] are the result, then the grown caches.
 */
@IgnorableReturnValue
internal fun NcnnGraph.attention(
    inputs: List<String>,
    heads: Int,
    query: Projection,
    key: Projection,
    value: Projection,
    output: Projection,
    cache: Boolean = false,
    outputs: List<String> = listOf(blob()),
    scale: Float? = null,
): List<String> {
    val weights = listOf(query, key, value, output).flatMap {
        listOf(NcnnWeight(it.weight, true), NcnnWeight(it.bias, false))
    }
    val attentionParams = params {
        this[0] = query.weight.shape[0]
        this[1] = heads
        this[2] = query.weight.size
        this[3] = key.weight.shape[1]
        this[4] = value.weight.shape[1]
        if (scale != null) this[6] = scale
        if (cache) this[7] = 1
    }
    return add("MultiHeadAttention", inputs, attentionParams, weights, outputs).outputs
}
