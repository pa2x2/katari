package app.katari.sync.server.file

import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import java.nio.file.Path
import kotlin.io.path.outputStream

/**
 * Writes the client's [bytes] into [upload] and returns how many there were, or null as soon as they pass [maxBytes].
 * [onChunk] sees each chunk as it is written.
 *
 * Waits for the bytes by suspending, never on a thread: the engine reads every connection, this one included, on the
 * threads a blocked read would hold, so enough uploads waiting at once would stop them all.
 */
internal suspend fun receiveUpload(
    bytes: ByteReadChannel,
    upload: Path,
    maxBytes: Long,
    onChunk: (ByteArray, Int) -> Unit = { _, _ -> },
): Long? {
    val buffer = ByteArray(BUFFER_BYTES)
    var size = 0L
    upload.outputStream().use { out ->
        while (true) {
            val read = bytes.readAvailable(buffer)
            if (read < 0) break
            size += read
            if (size > maxBytes) return null
            onChunk(buffer, read)
            out.write(buffer, 0, read)
        }
    }
    return size
}

private const val BUFFER_BYTES = 64 * 1024
