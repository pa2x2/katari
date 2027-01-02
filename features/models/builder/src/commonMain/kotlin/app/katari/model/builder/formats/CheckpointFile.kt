package app.katari.model.builder.formats

import app.katari.core.common.storage.readStart
import app.katari.model.builder.UnsupportedModelException
import app.katari.model.builder.formats.pytorch.readPytorchCheckpoint
import app.katari.model.builder.formats.safetensors.readSafetensors
import app.katari.model.builder.tensor.Tensor
import java.io.File

/** Float tensors of a `torch.save` zip checkpoint or a safetensors file, whichever [file] is. */
internal fun readCheckpoint(file: File): Map<String, Tensor> {
    val start = file.inputStream().use { it.readStart(SAFETENSORS_HEADER_START + 1) }
    return when {
        start.size > ZIP_SIGNATURE.size && start.copyOf(ZIP_SIGNATURE.size).contentEquals(ZIP_SIGNATURE) ->
            readPytorchCheckpoint(file)
        start.size > SAFETENSORS_HEADER_START && start[SAFETENSORS_HEADER_START] == '{'.code.toByte() ->
            readSafetensors(file)
        // torch.save wrote bare pickles before PyTorch 1.6; old ESRGAN checkpoints are among them.
        start.firstOrNull() == PICKLE_PROTOCOL -> throw UnsupportedModelException(
            "checkpoint in torch.save's legacy format",
        )
        else -> throw UnsupportedModelException("neither a PyTorch nor a safetensors checkpoint")
    }
}

private val ZIP_SIGNATURE = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
private const val SAFETENSORS_HEADER_START = 8
private const val PICKLE_PROTOCOL = 0x80.toByte()
