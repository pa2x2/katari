package app.katari.model.builder.formats.pytorch

import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.storage.StoredElementType
import app.katari.model.builder.formats.storage.bytesAt
import app.katari.model.builder.formats.storage.mapReadOnly
import app.katari.model.builder.formats.storage.storedTensor
import app.katari.model.builder.tensor.Tensor
import java.io.File

/**
 * Float tensors of a `torch.save` zip checkpoint (`pytorch_model.bin`): `<root>/data.pkl` describes the tensors,
 * `<root>/data/<key>` holds each storage's raw elements. Integer tensors (position id buffers) are left out.
 */
internal fun readPytorchCheckpoint(file: File): Map<String, Tensor> {
    val buffer = file.mapReadOnly()
    val entries = buffer.storedZipEntries()
    val pickleName = entries.keys.singleOrNull { it.endsWith("/data.pkl") }
        ?: throw UnsupportedModelException("checkpoint without a stored data.pkl")
    val root = pickleName.removeSuffix("data.pkl")
    val pickle = entries.getValue(pickleName)
    val pickleBytes = buffer.bytesAt(pickle.offset, pickle.size)
    return readStateDictPickle(pickleBytes).mapNotNull { (name, tensor) ->
        val type = elementTypes[tensor.storage.kind] ?: return@mapNotNull null
        val storage = entries["${root}data/${tensor.storage.key}"]
            ?: throw UnsupportedModelException("storage ${tensor.storage.key} of $name is missing or compressed")
        name to buffer.storedTensor(storage.offset + tensor.offset * type.bytes, type, tensor.shape, tensor.strides)
    }.toMap()
}

private val elementTypes = mapOf(
    "FloatStorage" to StoredElementType.Float32,
    "HalfStorage" to StoredElementType.Float16,
    "BFloat16Storage" to StoredElementType.BFloat16,
)
