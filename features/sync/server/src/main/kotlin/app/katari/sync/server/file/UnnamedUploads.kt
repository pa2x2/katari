package app.katari.sync.server.file

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.http.SyncHttp
import io.ktor.utils.io.ByteReadChannel
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.deleteIfExists
import kotlin.io.path.fileSize
import kotlin.io.path.inputStream

/**
 * Uploads of a sender that can't name a file by its content as devices do: a browser hashes only on pages it got over
 * HTTPS. It makes up an id to send a file's parts under, and the server names the file once all of it came.
 */
class UnnamedUploads(
    private val content: FileContentStore,
    private val partials: PartialFiles,
    private val files: FileTransfers,
    private val maxFileBytes: Long,
) {
    /** What became of the last uploads, for a sender that never got the answer to its last part and sends it again. */
    private val stored = RecentlyUsed<Path, UnnamedUploadOutcome.Stored>(REMEMBERED_UPLOADS)

    /**
     * Takes a part of the upload [id] as [FileTransfers.uploadPart] does. With [repack], what is kept is what that
     * writes to its second file from the first, which has everything that came.
     */
    suspend fun uploadPart(
        accountId: Long,
        category: FileCategory,
        id: String,
        offset: Long,
        size: Long,
        bytes: ByteReadChannel,
        repack: ((Path, Path) -> Unit)? = null,
    ): UnnamedUploadOutcome {
        val part = content.newUpload()
        try {
            receiveUpload(bytes, part, SyncHttp.MAX_PART_BYTES) ?: return UnnamedUploadOutcome.TooLarge
            if (size > maxFileBytes) return UnnamedUploadOutcome.TooLarge
            return partials.withFile(content.partialPathOf(accountId, id)) { partial ->
                stored[partial.path]?.let { return@withFile it }
                if (!files.hasRoomFor(accountId, size)) return@withFile UnnamedUploadOutcome.StorageFull
                partial.take(part, offset, size)
                if (partial.length < size) return@withFile UnnamedUploadOutcome.Received(partial.length)
                try {
                    finish(accountId, category, partial, repack)
                } finally {
                    partial.forget()
                }
            }
        } finally {
            part.deleteIfExists()
        }
    }

    private fun finish(
        accountId: Long,
        category: FileCategory,
        partial: PartialFiles.PartialFile,
        repack: ((Path, Path) -> Unit)?,
    ): UnnamedUploadOutcome {
        if (repack == null) return store(StoredFile(accountId, category, partial.sha256()), partial.path, partial.path)
        val repacked = content.newUpload()
        try {
            repack(partial.path, repacked)
            return store(StoredFile(accountId, category, repacked.sha256()), repacked, partial.path)
        } finally {
            repacked.deleteIfExists()
        }
    }

    private fun store(file: StoredFile, arrived: Path, upload: Path): UnnamedUploadOutcome {
        val size = arrived.fileSize()
        if (files.store(file, arrived, size) !is UploadOutcome.Received) return UnnamedUploadOutcome.StorageFull
        return UnnamedUploadOutcome.Stored(file.sha256, size).also { stored[upload] = it }
    }

    private fun Path.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        inputStream().use { input ->
            val buffer = ByteArray(BUFFER_BYTES)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHexString()
    }

    private companion object {
        const val REMEMBERED_UPLOADS = 1000
        const val BUFFER_BYTES = 256 * 1024
    }
}

sealed interface UnnamedUploadOutcome {
    /** The server has this many bytes of the file from its start. */
    data class Received(val bytes: Long) : UnnamedUploadOutcome

    /** All of it came, and this is what the account's file is called and how long it is. */
    data class Stored(val sha256: String, val size: Long) : UnnamedUploadOutcome

    data object TooLarge : UnnamedUploadOutcome

    data object StorageFull : UnnamedUploadOutcome
}
