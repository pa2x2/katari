package app.katari.model.builder.converters.paddle

import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.NcnnLayer
import app.katari.model.builder.graph.NcnnWeight
import app.katari.model.builder.tensor.Tensor
import app.katari.model.builder.tensor.foldBatchNorm
import app.katari.model.builder.tensor.plus
import app.katari.model.builder.tensor.reshaped

/**
 * Folds a batch norm, or the addition of a per-channel constant, into the convolution or matrix product that alone
 * feeds it. [output] stays as it is, since callers read it by name.
 */
internal fun NcnnGraph.foldIntoProducers(output: String) {
    do {
        var folded = false
        for (layer in layers.toList()) {
            if (layer.type in producers && fold(layer, output)) folded = true
        }
    } while (folded)
}

private val producers = setOf("Convolution", "ConvolutionDepthWise", "Deconvolution", "Gemm", "InnerProduct")

private fun NcnnGraph.fold(layer: NcnnLayer, output: String): Boolean {
    val result = layer.outputs[0]
    val next = consumers(result).singleOrNull() ?: return false
    if (result == output) return false
    val outputs = if (layer.type == "Gemm") layer.params.int(8) else layer.params.int(0)
    val weight = layer.weights[0].tensor
    val bias = layer.weights.getOrNull(1)?.tensor
    val folded = when {
        next.type == "BatchNorm" && layer.type != "Gemm" && layer.type != "InnerProduct" -> {
            val (gamma, mean, variance, beta) = next.weights.map { it.tensor }
            foldBatchNorm(weight, bias, gamma, beta, mean, variance, next.params.float(1)).let { it.weight to it.bias }
        }
        next.type == "BinaryOp" && next.params.int(0) == 0 && next.inputs.size == 2 -> {
            val constant =
                layers.singleOrNull { it.type == "MemoryData" && it.outputs[0] in next.inputs } ?: return false
            val addend = constant.weights[0].tensor
            if (addend.size != outputs) return false
            layers.remove(constant)
            weight to ((bias ?: Tensor.zeros(outputs)) + addend.reshaped(outputs))
        }
        else -> return false
    }
    // Gemm loads its bias with a storage flag; convolutions and inner products load theirs raw.
    layer.weights = listOf(NcnnWeight(folded.first, true), NcnnWeight(folded.second, layer.type == "Gemm"))
    when (layer.type) {
        "Gemm" -> {
            layer.params[6] = 1
            layer.params[10] = 4
        }
        "InnerProduct" -> layer.params[1] = 1
        else -> layer.params[5] = 1
    }
    layer.outputs = next.outputs
    layers.remove(next)
    return true
}
