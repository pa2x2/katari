package app.katari.model.builder.formats.safetensors

import app.katari.model.builder.formats.storage.StoredElementType
import app.katari.model.builder.formats.storage.bytesAt
import app.katari.model.builder.formats.storage.mapReadOnly
import app.katari.model.builder.formats.storage.storedTensor
import app.katari.model.builder.tensor.Tensor
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File

/**
 * Float tensors of a safetensors file: an 8-byte header length, a JSON header of each tensor's type, shape and byte
 * range, then the data. Integer tensors (batch norm counters, position id buffers) are left out.
 */
internal fun readSafetensors(file: File): Map<String, Tensor> {
    val buffer = file.mapReadOnly()
    val headerLength = buffer.getLong(0).toInt()
    val headerText = buffer.bytesAt(HEADER_LENGTH_BYTES, headerLength).decodeToString()
    val header = json.parseToJsonElement(headerText) as JsonObject
    val dataStart = HEADER_LENGTH_BYTES + headerLength
    return header.filterKeys { it != METADATA_KEY }.mapNotNull { (name, element) ->
        val entry = json.decodeFromJsonElement<SafetensorsEntry>(element)
        val type = elementTypes[entry.dtype] ?: return@mapNotNull null
        name to buffer.storedTensor(dataStart + entry.dataOffsets[0].toInt(), type, entry.shape)
    }.toMap()
}

private val elementTypes = mapOf(
    "F32" to StoredElementType.Float32,
    "F16" to StoredElementType.Float16,
    "BF16" to StoredElementType.BFloat16,
)

private const val HEADER_LENGTH_BYTES = 8
private const val METADATA_KEY = "__metadata__"

private val json = Json { ignoreUnknownKeys = true }

@Serializable
private class SafetensorsEntry(
    val dtype: String,
    val shape: List<Int>,
    @SerialName("data_offsets") val dataOffsets: List<Long>,
)
