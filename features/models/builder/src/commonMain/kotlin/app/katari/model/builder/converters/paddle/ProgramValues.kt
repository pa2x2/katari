package app.katari.model.builder.converters.paddle

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.paddle.PaddleOp
import app.katari.model.builder.tensor.Tensor
import app.katari.model.builder.tensor.reshaped
import app.katari.model.builder.tensor.transposed

/**
 * What the converter knows about a program's values before lowering: weights and other float constants, integer
 * lists (constants, and shapes computed from activations, where -1 is a size known only at run time), the items of
 * combined values, and aliases of values that pass another through unchanged.
 */
internal class ProgramValues(ops: List<PaddleOp>, private val parameters: Map<String, Tensor>) {
    private val shapes = buildMap {
        ops.forEach { op ->
            op.outputs.zip(op.outputShapes).forEach { (id, shape) ->
                if (shape !=
                    null
                ) {
                    put(id, shape)
                }
            }
        }
    }
    private val producers = buildMap { ops.forEach { op -> op.outputs.forEach { put(it, op) } } }
    private val aliases = mutableMapOf<Int, Int>()
    private val tensors = mutableMapOf<Int, Tensor>()
    private val integers = mutableMapOf<Int, List<Long>>()
    private val combined = mutableMapOf<Int, List<Int>>()

    fun resolve(id: Int): Int {
        var current = id
        while (true) current = aliases[current] ?: return current
    }

    fun alias(id: Int, target: Int) {
        aliases[id] = target
    }

    fun isConstant(id: Int): Boolean = resolve(id) in tensors

    fun tensor(id: Int): Tensor = tensors[resolve(id)] ?: throw UnsupportedModelException("value $id is not a constant")

    fun hasIntegers(id: Int): Boolean = resolve(id) in integers

    fun integers(id: Int): List<Long> =
        integers[resolve(id)] ?: throw UnsupportedModelException("value $id is not known while converting")

    fun items(id: Int): List<Int> =
        combined[resolve(id)] ?: throw UnsupportedModelException("value $id is not combined")

    fun shape(id: Int): List<Int>? = shapes[resolve(id)]

    fun rank(id: Int): Int = shape(id)?.size ?: throw UnsupportedModelException("value $id has no static rank")

    fun producer(id: Int): PaddleOp =
        producers[resolve(id)] ?: throw UnsupportedModelException("value $id has no producer")

    /** Records constants and shape arithmetic and returns the ops that are left to lower, in program order. */
    fun fold(ops: List<PaddleOp>): List<PaddleOp> {
        val definitions = ops.filterNot(::define)
        return definitions.filterNot(::evaluate)
    }

    private fun define(op: PaddleOp): Boolean {
        val output = op.outputs.firstOrNull() ?: return false
        when (op.kind) {
            "p" -> tensors[output] = parameters.getValue(op.parameterName ?: return false)
            "full" -> {
                val shape = op.ints("shape") ?: op.missing("shape")
                val value = op.double("value") ?: op.missing("value")
                if (op.text("dtype").orEmpty().contains("int")) {
                    integers[output] = List(shape.fold(1, Int::times)) { value.toLong() }
                } else {
                    tensors[output] = Tensor(shape) { FloatArray(shape.fold(1, Int::times)) { value.toFloat() } }
                }
            }
            "full_int_array" -> integers[output] = op.longs("value") ?: op.missing("value")
            "combine" -> combined[output] = op.inputs
            "assign" -> alias(output, op.inputs[0])
            "dropout" -> {
                if (op.bool("is_test") != true || op.text("mode") != "upscale_in_train") {
                    throw UnsupportedModelException("dropout outside inference mode")
                }
                alias(output, op.inputs[0])
            }
            else -> return false
        }
        return true
    }

    private fun evaluate(op: PaddleOp): Boolean {
        val output = op.outputs.firstOrNull() ?: return false
        val source = op.inputs.firstOrNull() ?: return false
        when {
            op.kind == "shape64" -> integers[output] =
                (shape(source) ?: return false).map { if (it >= 0) it.toLong() else -1L }
            op.kind == "slice" && hasIntegers(source) -> integers[output] = sliceIntegers(op)
            op.kind == "stack" && op.int("axis") == 0 -> integers[output] = items(source).map {
                integers(it).singleOrNull() ?: throw UnsupportedModelException("stack of a tensor")
            }
            op.kind == "reshape" && isConstant(source) -> {
                val constant = tensor(source)
                val target = integers(op.inputs[1]).mapIndexed { axis, size ->
                    if (size == 0L) constant.shape[axis] else size.toInt()
                }
                tensors[output] = constant.reshaped(*target.toIntArray())
            }
            op.kind == "transpose" && isConstant(source) ->
                tensors[output] = tensor(source).transposed(*(op.ints("perm") ?: op.missing("perm")).toIntArray())
            else -> return false
        }
        return true
    }

    private fun sliceIntegers(op: PaddleOp): List<Long> {
        if (op.ints("axes") != listOf(0)) throw UnsupportedModelException("slice of a shape on another axis")
        val source = integers(op.inputs[0])
        fun bound(value: Long): Int = (
            if (value <
                0
            ) {
                value + source.size
            } else {
                value
            }
            ).coerceIn(0, source.size.toLong()).toInt()
        val start = bound(integers(op.inputs[1]).single())
        val part = source.subList(start, maxOf(start, bound(integers(op.inputs[2]).single())))
        if (op.ints("decrease_axis") == listOf(0) && part.size != 1) throw UnsupportedModelException("decreasing slice")
        return part
    }
}
