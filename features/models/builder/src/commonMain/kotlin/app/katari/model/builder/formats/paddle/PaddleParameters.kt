package app.katari.model.builder.formats.paddle

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.storage.StoredElementType
import app.katari.model.builder.formats.storage.mapReadOnly
import app.katari.model.builder.formats.storage.storedTensor
import app.katari.model.builder.tensor.Tensor
import java.io.File
import java.nio.ByteBuffer

/**
 * The tensors of a combined `.pdiparams`, which holds them without names in the sorted order of the program's
 * parameter names. Each is a LoD tensor: versions, LoD levels, a protobuf `TensorDesc` (type, dims), then the data.
 */
internal fun readPaddleParameters(file: File): List<Tensor> {
    val buffer = file.mapReadOnly()
    val tensors = mutableListOf<Tensor>()
    var position = 0
    while (position < buffer.limit()) {
        position += 4
        val lodLevels = buffer.getLong(position)
        position += 8
        repeat(lodLevels.toInt()) { position += 8 + buffer.getLong(position).toInt() }
        position += 4
        val descriptionLength = buffer.getInt(position)
        position += 4
        val description = buffer.tensorDescription(position, position + descriptionLength)
        position += descriptionLength
        if (description.type != FLOAT32) {
            throw UnsupportedModelException("parameter ${tensors.size} has Paddle type ${description.type}")
        }
        tensors += buffer.storedTensor(position, StoredElementType.Float32, description.dims)
        position += description.dims.fold(1, Int::times) * StoredElementType.Float32.bytes
    }
    return tensors
}

private const val FLOAT32 = 5

private class TensorDescription(val type: Int, val dims: List<Int>)

private fun ByteBuffer.tensorDescription(start: Int, end: Int): TensorDescription {
    var position = start
    fun varint(): Long {
        var value = 0L
        var shift = 0
        while (true) {
            val byte = get(position++).toInt()
            value = value or ((byte and 0x7F).toLong() shl shift)
            if (byte and 0x80 == 0) return value
            shift += 7
        }
    }
    var type = -1
    val dims = mutableListOf<Int>()
    while (position < end) {
        val key = varint().toInt()
        when (key shr 3 to (key and 7)) {
            1 to 0 -> type = varint().toInt()
            2 to 0 -> dims += varint().toInt()
            2 to 2 -> {
                val packedEnd = varint().toInt() + position
                while (position < packedEnd) dims += varint().toInt()
            }
            else -> throw UnsupportedModelException("TensorDesc field ${key shr 3} of wire type ${key and 7}")
        }
    }
    return TensorDescription(type, dims)
}
