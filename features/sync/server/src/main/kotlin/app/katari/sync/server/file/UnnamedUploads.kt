package app.katari.sync.server.file

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.http.SyncHttp
import io.ktor.utils.io.ByteReadChannel
import java.io.OutputStream
import java.nio.file.Path
import kotlin.io.path.deleteIfExists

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
     * writes from the file with everything that came.
     */
    suspend fun uploadPart(
        accountId: Long,
        category: FileCategory,
        id: String,
        offset: Long,
        size: Long,
        bytes: ByteReadChannel,
        repack: ((Path, OutputStream) -> Unit)? = null,
    ): UnnamedUploadOutcome {
        val part = content.newUpload()
        try {
            receiveUpload(bytes, part, SyncHttp.MAX_PART_BYTES) ?: return UnnamedUploadOutcome.TooLarge
            if (size > maxFileBytes) return UnnamedUploadOutcome.TooLarge
            return partials.withFile(content.partialPathOf(accountId, id)) { partial ->
                stored[partial.path]?.let { return@withFile it }
                if (!files.hasRoomFor(accountId, size)) return@withFile UnnamedUploadOutcome.StorageFull
                if (size - partial.length > files.freeSpace()) return@withFile UnnamedUploadOutcome.DiskFull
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
        repack: ((Path, OutputStream) -> Unit)?,
    ): UnnamedUploadOutcome {
        val kept = if (repack == null) {
            StoredFile(accountId, category, partial.sha256()).let { file ->
                val size = partial.length
                if (files.store(file, partial.path, size) is UploadOutcome.Received) file to size else null
            }
        } else {
            files.prepare { repack(partial.path, it) }.use { packed ->
                packed.keep(accountId, category)?.let { it to packed.size }
            }
        }
        val (file, size) = kept ?: return UnnamedUploadOutcome.StorageFull
        return UnnamedUploadOutcome.Stored(file.sha256, size).also { stored[partial.path] = it }
    }

    private companion object {
        const val REMEMBERED_UPLOADS = 1000
    }
}

sealed interface UnnamedUploadOutcome {
    /** The server has this many bytes of the file from its start. */
    data class Received(val bytes: Long) : UnnamedUploadOutcome

    /** All of it came, and this is what the account's file is called and how long it is. */
    data class Stored(val sha256: String, val size: Long) : UnnamedUploadOutcome

    data object TooLarge : UnnamedUploadOutcome

    /** It doesn't fit in what the account can store. */
    data object StorageFull : UnnamedUploadOutcome

    /** It doesn't fit on the server's disk. */
    data object DiskFull : UnnamedUploadOutcome
}
