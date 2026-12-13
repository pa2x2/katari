package app.katari.model.builder.converters.paddle

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.paddle.PaddleOp
import app.katari.model.builder.graph.NcnnWeight
import app.katari.model.builder.graph.Projection
import app.katari.model.builder.graph.attention
import app.katari.model.builder.graph.gemmParams
import app.katari.model.builder.graph.params
import app.katari.model.builder.tensor.Tensor
import app.katari.model.builder.tensor.columns
import app.katari.model.builder.tensor.reshaped
import app.katari.model.builder.tensor.transposed

internal fun PaddleLowering.layerNorm(op: PaddleOp) {
    val gamma = values.tensor(op.inputs[1])
    val beta = values.tensor(op.inputs[2])
    if (op.int("begin_norm_axis") != values.rank(op.inputs[0]) - 1) {
        throw UnsupportedModelException("layer norm over several axes")
    }
    emit(
        "LayerNorm",
        op,
        params {
            this[0] = gamma.size
            this[1] = (op.double("epsilon") ?: op.missing("epsilon")).toFloat()
            this[2] = 1
        },
        listOf(NcnnWeight(gamma, false), NcnnWeight(beta, false)),
    )
}

/** Only products with a constant matrix, which Paddle stores input first. */
internal fun PaddleLowering.matmul(op: PaddleOp) {
    if (!values.isConstant(op.inputs[1]) || op.bool("transpose_x") == true) {
        throw UnsupportedModelException("matmul of two activations")
    }
    val stored = values.tensor(op.inputs[1])
    if (stored.shape.size != 2) throw UnsupportedModelException("matmul with a weight of rank ${stored.shape.size}")
    val weight = if (op.bool("transpose_y") == true) stored else stored.transposed(1, 0)
    val (outputs, inputs) = weight.shape
    emit("Gemm", op, gemmParams(outputs, inputs, bias = false), listOf(NcnnWeight(weight, true)))
}

internal fun PaddleLowering.softmax(op: PaddleOp) {
    val axis = (op.int("axis") ?: op.missing("axis")).mod(values.rank(op.inputs[0]))
    emit(
        "Softmax",
        op,
        params {
            this[0] = axis - 1
            this[1] = 1
        },
    )
}

/** The fused attention's qkv projection is one input-first matrix whose columns are q, then k, then v. */
internal fun PaddleLowering.selfAttention(step: LoweringStep.SelfAttention) {
    val embedding = step.outputWeight.shape[0]
    fun projection(index: Int): Projection {
        val columns = index * embedding until (index + 1) * embedding
        return Projection(
            weight = step.qkvWeight.columns(columns.first, columns.last + 1).transposed(1, 0),
            bias = step.qkvBias.range(columns.first, columns.last + 1),
        )
    }
    val output = Projection(step.outputWeight.transposed(1, 0), step.outputBias)
    graph.attention(
        inputs = listOf(blob(step.input)),
        heads = step.heads,
        query = projection(0),
        key = projection(1),
        value = projection(2),
        output = output,
        outputs = listOf(step.output.toString()),
        scale = step.scale,
    )
}

private fun Tensor.range(from: Int, to: Int): Tensor = reshaped(1, -1).columns(from, to).reshaped(to - from)
