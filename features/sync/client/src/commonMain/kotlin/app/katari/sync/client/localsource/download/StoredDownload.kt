package app.katari.sync.client.localsource.download

import app.katari.sync.client.server.DownloadTarget
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.openOutputStream
import java.io.IOException
import java.io.OutputStream

/** The storage took no more of a file, or gave none. Not an [IOException], which a download takes for the network's. */
internal class StorageFailure(cause: IOException) : RuntimeException(cause)

/** Runs [block], which writes to the storage or reads from it, with its failures told apart from the network's. */
internal inline fun <T> storing(block: () -> T): T = try {
    block()
} catch (e: IOException) {
    throw StorageFailure(e)
}

/** [file] as what a download is written to. */
internal class StoredDownload(private val file: StorageFile) : DownloadTarget {
    override fun length(): Long = file.length()

    override fun open(append: Boolean): OutputStream = StoringStream(storing { file.openOutputStream(append) })
}

/** [target], such as a file in the cache, whose failures are told apart as those of [StoredDownload] are. */
internal class CachedDownload(private val target: DownloadTarget) : DownloadTarget by target {
    override fun open(append: Boolean): OutputStream = StoringStream(storing { target.open(append) })
}

private class StoringStream(private val output: OutputStream) : OutputStream() {
    override fun write(byte: Int) = storing { output.write(byte) }

    override fun write(bytes: ByteArray, offset: Int, length: Int) = storing { output.write(bytes, offset, length) }

    override fun flush() = storing { output.flush() }

    override fun close() = storing { output.close() }
}
