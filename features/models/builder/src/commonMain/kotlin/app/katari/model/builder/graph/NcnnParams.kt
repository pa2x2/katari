package app.katari.model.builder.graph

internal sealed interface NcnnParam {
    data class IntValue(val value: Int) : NcnnParam

    data class FloatValue(val value: Float) : NcnnParam

    data class IntArrayValue(val values: List<Int>) : NcnnParam
}

internal class NcnnParams {
    private val entries = LinkedHashMap<Int, NcnnParam>()

    val all: Map<Int, NcnnParam> get() = entries

    operator fun set(id: Int, value: Int) {
        entries[id] = NcnnParam.IntValue(value)
    }

    operator fun set(id: Int, value: Float) {
        entries[id] = NcnnParam.FloatValue(value)
    }

    operator fun set(id: Int, values: List<Int>) {
        entries[id] = NcnnParam.IntArrayValue(values)
    }

    operator fun contains(id: Int): Boolean = id in entries

    fun int(id: Int): Int = (entries.getValue(id) as NcnnParam.IntValue).value

    fun float(id: Int): Float = (entries.getValue(id) as NcnnParam.FloatValue).value
}

internal fun params(build: NcnnParams.() -> Unit = {}): NcnnParams = NcnnParams().apply(build)

/**
 * The shape params of `MemoryData` and `Reshape` for a shape without the batch, outermost first: ncnn names the
 * dimensions w (0), h (1), d (11) and c (2) from the innermost out.
 */
internal fun shapeParams(shape: List<Int>): NcnnParams {
    val ids = when (shape.size) {
        1 -> listOf(0)
        2 -> listOf(1, 0)
        3 -> listOf(2, 1, 0)
        4 -> listOf(2, 11, 1, 0)
        else -> throw IllegalArgumentException("ncnn blobs have at most four dimensions, not ${shape.size}")
    }
    return params { ids.zip(shape).forEach { (id, size) -> this[id] = size } }
}
