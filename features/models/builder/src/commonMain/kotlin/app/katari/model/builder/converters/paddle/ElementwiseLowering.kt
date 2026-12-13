package app.katari.model.builder.converters.paddle

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.paddle.PaddleOp
import app.katari.model.builder.graph.BinaryOperation
import app.katari.model.builder.graph.params

/** [reversed] is [operation] with its operands swapped, used when the constant comes first. */
internal fun PaddleLowering.elementwise(op: PaddleOp, operation: BinaryOperation, reversed: BinaryOperation) {
    val (first, second) = op.inputs
    when {
        values.isConstant(first) && values.isConstant(second) ->
            throw UnsupportedModelException("${op.kind} of two constants")
        values.isConstant(first) -> constantOperand(op, second, first, reversed)
        values.isConstant(second) -> constantOperand(op, first, second, operation)
        else -> emit(
            "BinaryOp",
            op,
            params { this[0] = operation.code },
            inputs = listOf(blob(first), blob(second)),
        )
    }
}

private fun PaddleLowering.constantOperand(op: PaddleOp, activation: Int, constant: Int, operation: BinaryOperation) {
    val tensor = values.tensor(constant)
    if (tensor.size == 1) {
        scalarOperation(op, activation, operation, tensor.values()[0], op.outputs[0].toString())
    } else {
        emit(
            "BinaryOp",
            op,
            params { this[0] = operation.code },
            inputs = listOf(blob(activation), constantBlob(tensor, activation)),
        )
    }
}

private fun PaddleLowering.scalarOperation(
    op: PaddleOp,
    activation: Int,
    operation: BinaryOperation,
    value: Float,
    output: String,
    input: String = blob(activation),
) {
    emit(
        "BinaryOp",
        op,
        params {
            this[0] = operation.code
            this[1] = 1
            this[2] = value
        },
        inputs = listOf(input),
        output = output,
    )
}

internal fun PaddleLowering.scale(op: PaddleOp) {
    val factor = values.tensor(op.inputs[1]).values()[0]
    val bias = (op.double("bias") ?: 0.0).toFloat().let {
        if (op.bool("bias_after_scale") ==
            false
        ) {
            it * factor
        } else {
            it
        }
    }
    val output = op.outputs[0].toString()
    if (bias == 0f) {
        scalarOperation(op, op.inputs[0], BinaryOperation.Multiply, factor, output)
    } else {
        val scaled = "${output}_scaled"
        scalarOperation(op, op.inputs[0], BinaryOperation.Multiply, factor, scaled)
        scalarOperation(op, op.inputs[0], BinaryOperation.Add, bias, output, input = scaled)
    }
}

internal fun PaddleLowering.hardSwish(op: PaddleOp) {
    emit(
        "HardSwish",
        op,
        params {
            this[0] = 1f / 6
            this[1] = 0.5f
        },
    )
}

internal fun PaddleLowering.hardSigmoid(op: PaddleOp) {
    emit(
        "HardSigmoid",
        op,
        params {
            this[0] = (op.double("slope") ?: op.missing("slope")).toFloat()
            this[1] = (op.double("offset") ?: op.missing("offset")).toFloat()
        },
    )
}
