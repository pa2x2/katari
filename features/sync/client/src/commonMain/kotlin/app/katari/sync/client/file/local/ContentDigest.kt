package app.katari.sync.client.file.local

import app.katari.sync.records.payload.SyncedFile
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/** Names what is written to it by its SHA-256, as the protocol names files. */
internal class ContentDigest : OutputStream() {
    private val digest = MessageDigest.getInstance("SHA-256")
    private var size = 0L

    override fun write(byte: Int) = write(byteArrayOf(byte.toByte()))

    override fun write(bytes: ByteArray, offset: Int, length: Int) {
        digest.update(bytes, offset, length)
        size += length
    }

    /** What was written so far; nothing more is added after it. */
    fun content(): SyncedFile = SyncedFile(sha256 = digest.digest().toHexString(), size = size)
}

/** The content of [file]. */
internal fun contentOf(file: File): SyncedFile = file.inputStream().use(::contentOf)

/** What [input] gives. */
internal fun contentOf(input: InputStream): SyncedFile =
    ContentDigest().also { val _ = input.copyTo(it, READ_BYTES) }.content()

internal const val READ_BYTES = 64 * 1024
