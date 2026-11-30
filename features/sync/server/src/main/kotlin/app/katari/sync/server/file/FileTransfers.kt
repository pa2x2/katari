package app.katari.sync.server.file

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileClaimRequest
import app.katari.sync.protocol.file.FileClaimResponse
import app.katari.sync.server.storage.ServerStorage
import app.katari.sync.server.storage.StorageThreads
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.withContext
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.deleteIfExists
import kotlin.time.Clock

/**
 * Uploads, claims and downloads of an account's files. The index row is written before a file is moved into place,
 * so a crash between the two leaves a row without a file, which a claim reports as missing and an upload repairs,
 * rather than a file nothing would ever remove.
 */
class FileTransfers(
    private val storage: ServerStorage,
    private val content: FileContentStore,
    private val clock: Clock,
    private val maxFileBytes: Long,
) {
    fun claim(accountId: Long, request: FileClaimRequest): FileClaimResponse {
        val now = clock.now().toEpochMilliseconds()
        val missing = storage.transaction {
            request.files.filterNot { reference ->
                val file = StoredFile(accountId, reference.category, reference.sha256)
                storage.files.claim(file, now) && content.exists(file)
            }
        }
        return FileClaimResponse(missing = missing)
    }

    suspend fun upload(accountId: Long, category: FileCategory, sha256: String, bytes: ByteReadChannel): UploadOutcome {
        val upload = content.newUpload()
        try {
            val received = receive(bytes, upload) ?: return UploadOutcome.TooLarge
            if (received.sha256 != sha256) return UploadOutcome.HashMismatch
            val file = StoredFile(accountId, category, sha256)
            withContext(StorageThreads) {
                storage.transaction { storage.files.record(file, received.size, clock.now().toEpochMilliseconds()) }
                content.moveIntoPlace(upload, file)
            }
            return UploadOutcome.Stored
        } finally {
            upload.deleteIfExists()
        }
    }

    /** Null when the account has no such file. */
    fun download(accountId: Long, category: FileCategory, sha256: String): Path? =
        content.pathOf(StoredFile(accountId, category, sha256)).takeIf { it.toFile().isFile }

    private suspend fun receive(bytes: ByteReadChannel, upload: Path): Received? {
        val digest = MessageDigest.getInstance("SHA-256")
        val size = receiveUpload(bytes, upload, maxFileBytes) { chunk, length -> digest.update(chunk, 0, length) }
            ?: return null
        return Received(sha256 = digest.digest().toHexString(), size = size)
    }

    private class Received(val sha256: String, val size: Long)
}

enum class UploadOutcome {
    Stored,

    /** The bytes do not hash to the name they were uploaded under; nothing was kept. */
    HashMismatch,
    TooLarge,
}
