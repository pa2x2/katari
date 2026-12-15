package app.katari.model.builder.architectures.upscaler.span

import app.katari.model.builder.architectures.CheckpointWeights
import app.katari.model.builder.tensor.FoldedConvolution
import app.katari.model.builder.tensor.Tensor

/**
 * SPAN's `Conv3XC` trains a 1×1 → 3×3 → 1×1 chain beside a 1×1 shortcut and runs them as one 3×3 convolution. Its
 * `eval_conv` weights can be stale in a checkpoint, so they are folded again from the branches, as Spandrel does.
 */
internal fun CheckpointWeights.foldedBranches(name: String): FoldedConvolution {
    val expand = this["$name.conv.0.weight"]
    val spatial = this["$name.conv.1.weight"]
    val reduce = this["$name.conv.2.weight"]
    val shortcut = this["$name.sk.weight"]
    val inputs = expand.shape[1]
    val expanded = expand.shape[0]
    val middle = spatial.shape[0]
    val outputs = reduce.shape[0]
    val kernel = spatial.shape[2]
    val area = kernel * kernel
    val weight = Tensor(listOf(outputs, inputs, kernel, kernel)) {
        val expandValues = expand.values()
        val spatialValues = spatial.values()
        val reduceValues = reduce.values()
        // The 3×3 times the first 1×1, laid out [middle, inputs, area], then the last 1×1 times that.
        val inner = FloatArray(middle * inputs * area)
        for (n in 0 until middle) {
            for (m in 0 until expanded) {
                for (i in 0 until inputs) {
                    val scale = expandValues[m * inputs + i]
                    for (k in 0 until area) {
                        inner[(n * inputs + i) * area + k] += spatialValues[(n * expanded + m) * area + k] * scale
                    }
                }
            }
        }
        val folded = FloatArray(outputs * inputs * area)
        for (o in 0 until outputs) {
            for (n in 0 until middle) {
                val scale = reduceValues[o * middle + n]
                for (index in 0 until inputs * area) {
                    folded[o * inputs * area + index] +=
                        inner[n * inputs * area + index] * scale
                }
            }
        }
        val shortcutValues = shortcut.values()
        for (o in 0 until outputs) {
            for (i in 0 until inputs) folded[(o * inputs + i) * area + area / 2] += shortcutValues[o * inputs + i]
        }
        folded
    }
    val bias = Tensor(listOf(outputs)) {
        val expandBias = this["$name.conv.0.bias"].values()
        val spatialValues = spatial.values()
        val spatialBias = this["$name.conv.1.bias"].values()
        val reduceValues = reduce.values()
        val middleBias = FloatArray(middle) { n ->
            var sum = spatialBias[n]
            for (m in 0 until expanded) {
                for (k in 0 until area) sum += spatialValues[(n * expanded + m) * area + k] * expandBias[m]
            }
            sum
        }
        val reduceBias = this["$name.conv.2.bias"].values()
        val shortcutBias = this["$name.sk.bias"].values()
        FloatArray(outputs) { o ->
            var sum = reduceBias[o] + shortcutBias[o]
            for (n in 0 until middle) sum += reduceValues[o * middle + n] * middleBias[n]
            sum
        }
    }
    return FoldedConvolution(weight, bias)
}
