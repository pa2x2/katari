package app.katari.model.builder.converters.paddle

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.paddle.PaddleOp

/**
 * Replaces each SVTR self-attention block with one step for ncnn `MultiHeadAttention`: a qkv projection reshaped to
 * [batch, tokens, 3, heads, head size] and transposed, q scaled, softmax of q·kᵀ, times v, transposed back, reshaped
 * and projected out. Any other shape of the block fails the conversion rather than lowering op by op.
 */
internal fun fuseSelfAttention(ops: List<PaddleOp>, values: ProgramValues): List<LoweringStep> {
    val consumers = mutableMapOf<Int, MutableList<PaddleOp>>()
    ops.forEach { op -> op.inputs.forEach { consumers.getOrPut(values.resolve(it), ::mutableListOf) += op } }
    fun only(op: PaddleOp, kind: String): PaddleOp {
        val users = consumers[values.resolve(op.outputs[0])].orEmpty()
        return users.singleOrNull()?.takeIf { it.kind == kind }
            ?: throw UnsupportedModelException("attention block: ${op.kind} isn't followed by $kind alone")
    }

    val fused = mutableMapOf<PaddleOp, LoweringStep.SelfAttention>()
    val removed = mutableSetOf<PaddleOp>()
    ops.filter { it.isAttentionSplit(values) }.forEach { reshape ->
        val target = values.integers(reshape.inputs[1])
        val qkvAdd = values.producer(reshape.inputs[0])
        val qkvProduct = values.producer(qkvAdd.inputs[0])
        if (qkvAdd.kind != "add" || qkvProduct.kind != "matmul") throw UnsupportedModelException("attention input")
        val layout = only(reshape, "transpose")
        if (layout.ints("perm") != listOf(2, 0, 3, 1, 4)) throw UnsupportedModelException("attention layout")
        val slices = consumers[values.resolve(layout.outputs[0])].orEmpty().filter { it.kind == "slice" }
            .associateBy { values.integers(it.inputs[1]).single().toInt() }
        val query = slices[0] ?: throw UnsupportedModelException("attention without a query slice")
        val key = slices[1] ?: throw UnsupportedModelException("attention without a key slice")
        val queryScale = only(query, "scale")
        val keyTransposed = only(key, "transpose")
        val scores = only(queryScale, "matmul")
        val softmax = only(scores, "softmax")
        val weighted = only(softmax, "matmul")
        val back = only(weighted, "transpose")
        val merge = only(back, "reshape")
        val outputProduct = only(merge, "matmul")
        val outputAdd = only(outputProduct, "add")
        removed += listOf(qkvProduct, qkvAdd, reshape, layout, queryScale, keyTransposed, scores, softmax) +
            listOf(weighted, back, merge, outputProduct) + slices.values
        fused[outputAdd] = LoweringStep.SelfAttention(
            input = qkvProduct.inputs[0],
            output = outputAdd.outputs[0],
            heads = target[3].toInt(),
            scale = values.tensor(queryScale.inputs[1]).values()[0],
            qkvWeight = values.tensor(qkvProduct.inputs[1]),
            qkvBias = values.tensor(qkvAdd.inputs[1]),
            outputWeight = values.tensor(outputProduct.inputs[1]),
            outputBias = values.tensor(outputAdd.inputs[1]),
        )
    }
    return ops.filterNot { it in removed }.map { fused[it] ?: LoweringStep.Operation(it) }
}

private fun PaddleOp.isAttentionSplit(values: ProgramValues): Boolean {
    if (kind != "reshape" || !values.hasIntegers(inputs[1])) return false
    val target = values.integers(inputs[1])
    return target.size == 5 && target[2] == 3L && target[3] > 0 && target[4] > 0
}
