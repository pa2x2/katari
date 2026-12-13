package app.katari.model.builder.converters.paddle

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.paddle.PaddleOp
import app.katari.model.builder.graph.params
import app.katari.model.builder.graph.shapeParams

internal fun PaddleLowering.reshape(op: PaddleOp) {
    val source = values.shape(op.inputs[0])
    val target = values.integers(op.inputs[1]).mapIndexed { axis, size ->
        when {
            size != 0L -> size.toInt()
            source != null && source[axis] > 0 -> source[axis]
            else -> -1
        }
    }
    emit("Reshape", op, reshapeParams(target))
}

internal fun PaddleLowering.reshapeToOutput(op: PaddleOp) {
    emit(
        "Reshape",
        op,
        reshapeParams(op.outputShapes[0] ?: throw UnsupportedModelException("${op.kind} without a shape")),
    )
}

/** [target] includes the batch; ncnn infers at most one size, marked -1. */
private fun reshapeParams(target: List<Int>) = target.drop(1).map { if (it < 0) -1 else it }.let { sizes ->
    if (sizes.count { it == -1 } > 1) throw UnsupportedModelException("reshape to $target with several unknown sizes")
    shapeParams(sizes)
}

internal fun PaddleLowering.transpose(op: PaddleOp) {
    val permutation = op.ints("perm") ?: op.missing("perm")
    if (permutation[0] != 0) throw UnsupportedModelException("transpose moving the batch: $permutation")
    val axes = permutation.drop(1).map { it - 1 }
    if (axes == axes.indices.toList()) {
        values.alias(op.outputs[0], op.inputs[0])
        return
    }
    val letters = when (axes.size) {
        2 -> "hw"
        3 -> "chw"
        else -> throw UnsupportedModelException("transpose of rank ${permutation.size}")
    }
    val order = axes.reversed().joinToString("") { letters[it].toString() }
    emit("Permute", op, params { this[0] = permuteOrders.getValue(order) })
}

/** ncnn `Permute` order types, named by the resulting layout from the innermost dimension out. */
private val permuteOrders = mapOf(
    "wh" to 0,
    "hw" to 1,
    "whc" to 0,
    "hwc" to 1,
    "wch" to 2,
    "cwh" to 3,
    "hcw" to 4,
    "chw" to 5,
)

internal fun PaddleLowering.concat(op: PaddleOp) {
    val items = values.items(op.inputs[0])
    val axis = values.integers(op.inputs[1]).first().toInt().mod(values.rank(items[0]))
    emit("Concat", op, params { this[0] = axis - 1 }, inputs = items.map(::blob))
}

internal fun PaddleLowering.nearestInterpolation(op: PaddleOp) {
    if (op.inputs.drop(1).any { it != 0 }) throw UnsupportedModelException("interpolation to a computed size")
    val (height, width) = op.doubles("scale") ?: op.missing("scale")
    emit(
        "Interp",
        op,
        params {
            this[0] = 1
            this[1] = height.toFloat()
            this[2] = width.toFloat()
        },
    )
}
