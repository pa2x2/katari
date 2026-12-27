package app.katari.sync.server.file

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileClaimRequest
import app.katari.sync.protocol.file.FileClaimResponse
import app.katari.sync.protocol.http.SyncHttp
import app.katari.sync.server.storage.ServerStorage
import app.katari.sync.server.storage.StorageThreads
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.nio.file.Path
import java.security.DigestOutputStream
import java.security.MessageDigest
import kotlin.io.path.deleteIfExists
import kotlin.io.path.fileSize
import kotlin.io.path.outputStream
import kotlin.time.Clock

/**
 * Uploads, claims and downloads of an account's files. The index row is written before a file is moved into place,
 * so a crash between the two leaves a row without a file, which a claim reports as missing and an upload repairs,
 * rather than a file nothing would ever remove.
 */
class FileTransfers(
    private val storage: ServerStorage,
    private val content: FileContentStore,
    private val partials: PartialFiles,
    private val clock: Clock,
    private val maxFileBytes: Long,
) {
    fun claim(accountId: Long, request: FileClaimRequest): FileClaimResponse {
        val missing = storage.transaction {
            request.files.filterNot { has(StoredFile(accountId, it.category, it.sha256)) }
        }
        val left = storage.read { storage.accounts.storageLeft(accountId) } ?: Long.MAX_VALUE
        return FileClaimResponse(missing, storageLeft = left.coerceIn(0, freeSpace()))
    }

    /** A whole file in one request, as apps before protocol version 6 send them. */
    suspend fun upload(accountId: Long, category: FileCategory, sha256: String, bytes: ByteReadChannel): UploadOutcome {
        val upload = content.newUpload()
        try {
            val received = receive(bytes, upload) ?: return UploadOutcome.TooLarge
            if (received.sha256 != sha256) return UploadOutcome.HashMismatch
            return withContext(StorageThreads) {
                store(StoredFile(accountId, category, sha256), upload, received.size)
            }
        } finally {
            upload.deleteIfExists()
        }
    }

    /**
     * Adds a part that starts at [offset] to what has come of the file, [size] bytes long as a whole, and stores it
     * once it is complete. A part that starts elsewhere than where the file has got to is not kept.
     */
    suspend fun uploadPart(
        accountId: Long,
        category: FileCategory,
        sha256: String,
        offset: Long,
        size: Long,
        bytes: ByteReadChannel,
    ): UploadOutcome {
        val part = content.newUpload()
        try {
            // Read whatever the answer will be: a device still sending when the server hangs up may never see it
            receiveUpload(bytes, part, SyncHttp.MAX_PART_BYTES) ?: return UploadOutcome.TooLarge
            if (size > maxFileBytes) return UploadOutcome.TooLarge
            val file = StoredFile(accountId, category, sha256)
            return partials.withFile(content.partialPathOf(file)) { partial -> take(file, partial, part, offset, size) }
        } finally {
            part.deleteIfExists()
        }
    }

    private fun take(
        file: StoredFile,
        partial: PartialFiles.PartialFile,
        part: Path,
        offset: Long,
        size: Long,
    ): UploadOutcome {
        if (storage.transaction { has(file) }) return UploadOutcome.Received(size)
        if (!storage.read { hasRoom(file, size) } || size - partial.length > freeSpace()) {
            return UploadOutcome.StorageFull
        }
        partial.take(part, offset, size)
        val received = partial.length
        if (received < size) return UploadOutcome.Received(received)
        val outcome = if (received == size && partial.sha256() == file.sha256) {
            store(file, partial.path, size)
        } else {
            UploadOutcome.HashMismatch
        }
        partial.forget()
        return outcome
    }

    /** Those of [files] the account doesn't have; the others count as claimed. */
    fun missing(files: Collection<StoredFile>): List<StoredFile> = storage.transaction { files.filterNot(::has) }

    /** Keeps [bytes] as a file of the account; null when it doesn't fit in what the account can store. */
    fun keep(accountId: Long, category: FileCategory, bytes: ByteArray): StoredFile? =
        prepare { it.write(bytes) }.use { it.keep(accountId, category) }

    /** A file made of what [write] writes, which belongs to no account until it is kept. */
    fun prepare(write: (OutputStream) -> Unit): PreparedFile {
        val path = content.newUpload()
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            DigestOutputStream(path.outputStream(), digest).use(write)
            return PreparedFile(path, digest.digest().toHexString(), path.fileSize())
        } catch (e: Throwable) {
            path.deleteIfExists()
            throw e
        }
    }

    /** A whole file, gone once it is closed unless it was kept. */
    inner class PreparedFile internal constructor(
        private val path: Path,
        private val sha256: String,
        val size: Long,
    ) : AutoCloseable {
        /** Makes it a file of the account; null when it doesn't fit in what the account can store. */
        fun keep(accountId: Long, category: FileCategory): StoredFile? =
            StoredFile(accountId, category, sha256).takeIf { store(it, path, size) is UploadOutcome.Received }

        override fun close() {
            path.deleteIfExists()
        }
    }

    /** Whether the account has [file], which counts as claiming it. Must run inside a transaction. */
    private fun has(file: StoredFile): Boolean =
        storage.files.claim(file, clock.now().toEpochMilliseconds()) && content.exists(file)

    /** Takes [arrived], which hashes to its name, as the account's [file] unless it doesn't fit in what it can store. */
    internal fun store(file: StoredFile, arrived: Path, size: Long): UploadOutcome {
        val fits = storage.transaction {
            hasRoom(file, size).also { fits ->
                if (fits) storage.files.record(file, size, clock.now().toEpochMilliseconds())
            }
        }
        if (!fits) return UploadOutcome.StorageFull
        content.moveIntoPlace(arrived, file)
        return UploadOutcome.Received(size)
    }

    /** How many bytes more of files the server's disk takes, whatever the account can store. */
    internal fun freeSpace(): Long = content.freeSpace()

    /** Whether [size] bytes more fit in what the account can store. */
    internal fun hasRoomFor(accountId: Long, size: Long): Boolean =
        storage.read { storage.accounts.storageLeft(accountId) }.let { left -> left == null || size <= left }

    private fun hasRoom(file: StoredFile, size: Long): Boolean {
        val left = storage.accounts.storageLeft(file.accountId) ?: return true
        // One the index has counts already: the server lost it, and it only comes back
        return size <= left || storage.files.contains(file)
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

sealed interface UploadOutcome {
    /** The account has this many bytes of the file from its start: all of them once it is stored. */
    data class Received(val bytes: Long) : UploadOutcome

    /** The bytes do not hash to the name they were uploaded under; nothing was kept. */
    data object HashMismatch : UploadOutcome

    data object TooLarge : UploadOutcome

    /**
     * The file doesn't fit in what the account can store ([app.katari.sync.server.account.AccountStore.storageLeft]),
     * or on the server's disk.
     */
    data object StorageFull : UploadOutcome
}
