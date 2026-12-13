package app.katari.model.builder.tensor

internal fun Tensor.reshaped(vararg shape: Int): Tensor {
    val known = shape.filter { it != -1 }.fold(1, Int::times)
    val resolved = shape.map { if (it == -1) size / known else it }
    require(resolved.fold(1, Int::times) == size) { "cannot reshape ${this.shape} to ${shape.toList()}" }
    return Tensor(resolved, ::values)
}

/** Index [index] of the outermost dimension. */
internal fun Tensor.row(index: Int): Tensor {
    val inner = size / shape[0]
    return Tensor(shape.drop(1)) { values().copyOfRange(index * inner, (index + 1) * inner) }
}

internal fun Tensor.transposed(vararg permutation: Int): Tensor {
    require(permutation.sorted() == shape.indices.toList()) { "permutation ${permutation.toList()} of $shape" }
    val target = permutation.map { shape[it] }
    val sourceStrides = strides(shape)
    val permutedStrides = IntArray(permutation.size) { sourceStrides[permutation[it]] }
    return Tensor(target) { stridedCopy(values(), target, permutedStrides) }
}

internal fun Tensor.columns(from: Int, to: Int): Tensor {
    require(shape.size == 2)
    val (rows, width) = shape
    return Tensor(listOf(rows, to - from)) {
        val source = values()
        FloatArray(rows * (to - from)) { source[(it / (to - from)) * width + from + it % (to - from)] }
    }
}

/** Every slice of the outermost dimension multiplied by its entry of [scale]. */
internal fun Tensor.scaledRows(scale: FloatArray): Tensor {
    require(scale.size == shape[0])
    val inner = size / shape[0]
    return Tensor(shape) {
        val result = values()
        for (index in result.indices) result[index] *= scale[index / inner]
        result
    }
}

internal operator fun Tensor.plus(other: Tensor): Tensor {
    require(shape == other.shape) { "adding $shape and ${other.shape}" }
    return Tensor(shape) {
        val result = values()
        val addend = other.values()
        for (index in result.indices) result[index] += addend[index]
        result
    }
}

/** Elements of [source] visited through [strides] (in elements, outermost first), as a dense row-major array. */
internal fun stridedCopy(source: FloatArray, shape: List<Int>, strides: IntArray): FloatArray {
    val result = FloatArray(shape.fold(1, Int::times))
    val index = IntArray(shape.size)
    var offset = 0
    for (position in result.indices) {
        result[position] = source[offset]
        var axis = shape.size - 1
        while (axis >= 0) {
            index[axis]++
            offset += strides[axis]
            if (index[axis] < shape[axis]) break
            offset -= strides[axis] * shape[axis]
            index[axis] = 0
            axis--
        }
    }
    return result
}

internal fun strides(shape: List<Int>): IntArray {
    val strides = IntArray(shape.size)
    var stride = 1
    for (axis in shape.indices.reversed()) {
        strides[axis] = stride
        stride *= shape[axis]
    }
    return strides
}
