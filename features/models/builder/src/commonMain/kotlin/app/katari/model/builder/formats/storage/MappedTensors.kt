package app.katari.model.builder.formats.storage

import app.katari.model.builder.tensor.Tensor
import app.katari.model.builder.tensor.halfToFloat
import app.katari.model.builder.tensor.stridedCopy
import app.katari.model.builder.tensor.strides
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

internal enum class StoredElementType(val bytes: Int) {
    Float32(4),
    Float16(2),
    BFloat16(2),
}

/** The mapping stays valid after the channel closes; the pages it reads come from the file, not from the heap. */
internal fun File.mapReadOnly(): ByteBuffer = RandomAccessFile(this, "r").use { file ->
    file.channel.map(FileChannel.MapMode.READ_ONLY, 0, file.length()).order(ByteOrder.LITTLE_ENDIAN)
}

internal fun ByteBuffer.bytesAt(offset: Int, length: Int): ByteArray =
    ByteArray(length).also { duplicate().apply { position(offset) }.get(it) }

/** [strides] count elements, outermost first; null means the elements are contiguous. */
internal fun ByteBuffer.storedTensor(
    byteOffset: Int,
    type: StoredElementType,
    shape: List<Int>,
    strides: List<Int>? = null,
): Tensor = Tensor(shape) {
    val size = shape.fold(1, Int::times)
    if (strides == null || strides == strides(shape).toList()) {
        readElements(byteOffset, type, size)
    } else {
        val span = shape.indices.sumOf { (shape[it] - 1) * strides[it] } + 1
        stridedCopy(readElements(byteOffset, type, span), shape, strides.toIntArray())
    }
}

private fun ByteBuffer.readElements(byteOffset: Int, type: StoredElementType, count: Int): FloatArray {
    val view = duplicate().order(ByteOrder.LITTLE_ENDIAN).apply { position(byteOffset) }
    val values = FloatArray(count)
    when (type) {
        StoredElementType.Float32 -> view.asFloatBuffer().get(values)
        StoredElementType.Float16 -> {
            val halves = view.asShortBuffer()
            for (index in values.indices) values[index] = halfToFloat(halves.get(index).toInt() and 0xFFFF)
        }
        StoredElementType.BFloat16 -> {
            val halves = view.asShortBuffer()
            for (index in values.indices) values[index] = Float.fromBits((halves.get(index).toInt() and 0xFFFF) shl 16)
        }
    }
    return values
}
