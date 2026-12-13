package app.katari.model.builder.converters.paddle

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.paddle.PaddleOp
import app.katari.model.builder.graph.BinaryOperation
import app.katari.model.builder.graph.NcnnGraph
import app.katari.model.builder.graph.NcnnLayer
import app.katari.model.builder.graph.NcnnParams
import app.katari.model.builder.graph.NcnnWeight
import app.katari.model.builder.graph.params
import app.katari.model.builder.tensor.Tensor
import app.katari.model.builder.tensor.reshaped

internal sealed interface LoweringStep {
    class Operation(val op: PaddleOp) : LoweringStep

    class SelfAttention(
        val input: Int,
        val output: Int,
        val heads: Int,
        val scale: Float,
        val qkvWeight: Tensor,
        val qkvBias: Tensor,
        val outputWeight: Tensor,
        val outputBias: Tensor,
    ) : LoweringStep
}

/**
 * Lowers ops one by one into ncnn layers. Paddle activations carry a leading batch of one, which ncnn blobs don't
 * have, so every axis shifts by one.
 */
internal class PaddleLowering(val values: ProgramValues) {
    val graph = NcnnGraph()
    var output: String? = null
        private set

    private val inputNames = mutableMapOf<Int, String>()
    private val constants = mutableSetOf<String>()

    /** ncnn global pooling yields a flat vector, and unary and elementwise layers keep it flat. */
    private val flat = mutableSetOf<String>()

    fun lower(step: LoweringStep) {
        when (step) {
            is LoweringStep.SelfAttention -> selfAttention(step)
            is LoweringStep.Operation -> lower(step.op)
        }
    }

    private fun lower(op: PaddleOp) {
        when (op.kind) {
            "data" -> {
                inputNames[op.outputs[0]] = INPUT
                graph.input(INPUT)
            }
            "fetch" -> output = blob(op.inputs[0])
            "conv2d" -> convolution(op, depthwise = false)
            "depthwise_conv2d" -> convolution(op, depthwise = true)
            "conv2d_transpose" -> deconvolution(op)
            "batch_norm_" -> batchNorm(op)
            "pool2d" -> pooling(op)
            "add" -> elementwise(op, BinaryOperation.Add, BinaryOperation.Add)
            "subtract" -> elementwise(op, BinaryOperation.Subtract, BinaryOperation.ReverseSubtract)
            "multiply" -> elementwise(op, BinaryOperation.Multiply, BinaryOperation.Multiply)
            "divide" -> elementwise(op, BinaryOperation.Divide, BinaryOperation.ReverseDivide)
            "scale" -> scale(op)
            "relu" -> emit("ReLU", op)
            "sigmoid" -> emit("Sigmoid", op)
            "swish" -> emit("Swish", op)
            "hardswish" -> hardSwish(op)
            "hardsigmoid" -> hardSigmoid(op)
            "nearest_interp" -> nearestInterpolation(op)
            "concat" -> concat(op)
            "reshape" -> reshape(op)
            "flatten", "squeeze" -> reshapeToOutput(op)
            "transpose" -> transpose(op)
            "layer_norm" -> layerNorm(op)
            "matmul" -> matmul(op)
            "softmax" -> softmax(op)
            else -> throw UnsupportedModelException("Paddle op ${op.kind}")
        }
    }

    fun blob(id: Int): String = values.resolve(id).let { inputNames[it] ?: it.toString() }

    fun isFlat(id: Int): Boolean = blob(id) in flat

    fun markFlat(blob: String) {
        flat += blob
    }

    @IgnorableReturnValue
    fun emit(
        type: String,
        op: PaddleOp,
        params: NcnnParams = params(),
        weights: List<NcnnWeight> = emptyList(),
        inputs: List<String> = listOf(blob(op.inputs[0])),
        output: String = op.outputs[0].toString(),
    ): NcnnLayer {
        val layer = graph.add(type, inputs, params, weights, listOf(output))
        if (type in flatPreserving && inputs.filterNot { it in constants }.all { it in flat }) flat += output
        return layer
    }

    /** A constant operand as a `MemoryData` blob, aligned for broadcasting against the activation [like]. */
    fun constantBlob(constant: Tensor, like: Int): String {
        val rank = values.rank(like)
        if (constant.shape.size > rank) throw UnsupportedModelException("constant of rank ${constant.shape.size}")
        val aligned = List(rank - constant.shape.size) { 1 } + constant.shape
        if (aligned[0] != 1) throw UnsupportedModelException("constant with a batch")
        val name = graph.memory(constant.reshaped(*aligned.drop(1).toIntArray()), "const${graph.layers.size}")
        constants += name
        return name
    }

    private companion object {
        const val INPUT = "in0"
        val flatPreserving = setOf("ReLU", "Sigmoid", "Swish", "HardSwish", "HardSigmoid", "BinaryOp")
    }
}
