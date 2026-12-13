package app.katari.model.builder.graph

import app.katari.model.builder.tensor.halfBits
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/**
 * Writes the `.param` text and streams the weights to the `.bin`, one tensor at a time. With [halfPrecision] the
 * storage-flagged weights are stored in fp16.
 */
internal fun NcnnGraph.write(graphFile: File, weightsFile: File, halfPrecision: Boolean) {
    val written = withSplits()
    graphFile.writeText(paramText(written))
    weightsFile.outputStream().buffered().use { output ->
        val sink = WeightSink(output)
        written.flatMap { it.weights }.forEach { weight ->
            when {
                !weight.storageFlagged -> sink.floats(weight.tensor.values())
                halfPrecision -> {
                    sink.int(FP16_STORAGE)
                    sink.halves(weight.tensor.values())
                }
                else -> {
                    sink.int(FP32_STORAGE)
                    sink.floats(weight.tensor.values())
                }
            }
        }
    }
}

private const val PARAM_MAGIC = 7767517
private const val FP32_STORAGE = 0
private const val FP16_STORAGE = 0x01306B47
private const val ARRAY_PARAM_BASE = -23300

/** ncnn hands each blob to one consumer, so a blob read by several layers goes through a `Split` first. */
private fun NcnnGraph.withSplits(): List<NcnnLayer> {
    val copies = layers.map { NcnnLayer(it.type, it.inputs, it.outputs, it.params, it.weights) }
    val uses = mutableMapOf<String, MutableList<Pair<NcnnLayer, Int>>>()
    copies.forEach { layer ->
        layer.inputs.forEachIndexed { position, blob -> uses.getOrPut(blob, ::mutableListOf) += layer to position }
    }
    return copies.flatMap { layer ->
        val splits = layer.outputs.mapNotNull { blob ->
            val readers = uses[blob]?.takeIf { it.size > 1 } ?: return@mapNotNull null
            val names = readers.indices.map { "${blob}_$it" }
            readers.zip(names).forEach { (use, name) -> use.first.inputs[use.second] = name }
            NcnnLayer("Split", listOf(blob), names, params(), emptyList())
        }
        listOf(layer) + splits
    }
}

private fun paramText(layers: List<NcnnLayer>): String = buildString {
    appendLine(PARAM_MAGIC)
    appendLine("${layers.size} ${layers.flatMap { it.outputs }.toSet().size}")
    layers.forEachIndexed { index, layer ->
        val fields =
            listOf(layer.type, "${layer.type.lowercase()}_$index", "${layer.inputs.size}", "${layer.outputs.size}") +
                layer.inputs + layer.outputs + layer.params.all.map { (id, value) -> paramField(id, value) }
        appendLine(fields.joinToString(" "))
    }
}

private fun paramField(id: Int, value: NcnnParam): String = when (value) {
    is NcnnParam.IntValue -> "$id=${value.value}"
    is NcnnParam.FloatValue -> "$id=${formatFloat(value.value)}"
    is NcnnParam.IntArrayValue -> "${ARRAY_PARAM_BASE - id}=${value.values.size},${value.values.joinToString(",")}"
}

/** ncnn tells a float param from an int by the presence of a decimal point or exponent. */
private fun formatFloat(value: Float): String = String.format(Locale.ROOT, "%e", value.toDouble())

private class WeightSink(private val output: OutputStream) {
    private val buffer = ByteBuffer.allocate(CHUNK_BYTES).order(ByteOrder.LITTLE_ENDIAN)

    fun int(value: Int) {
        room(4)
        buffer.putInt(value)
        flush()
    }

    fun floats(values: FloatArray) {
        values.forEach {
            room(4)
            buffer.putFloat(it)
        }
        flush()
    }

    /** ncnn reads fp16 weights in whole 4-byte words. */
    fun halves(values: FloatArray) {
        values.forEach {
            room(2)
            buffer.putShort(halfBits(it))
        }
        if (values.size % 2 == 1) {
            room(2)
            buffer.putShort(0)
        }
        flush()
    }

    private fun room(bytes: Int) {
        if (buffer.remaining() < bytes) flush()
    }

    private fun flush() {
        output.write(buffer.array(), 0, buffer.position())
        buffer.clear()
    }

    private companion object {
        const val CHUNK_BYTES = 1 shl 16
    }
}
