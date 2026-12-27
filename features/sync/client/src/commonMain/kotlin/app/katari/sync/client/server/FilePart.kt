package app.katari.sync.client.server

import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okio.Buffer
import okio.BufferedSink
import okio.ForwardingSource
import okio.source
import java.io.EOFException
import java.io.IOException
import java.io.InputStream

/** The [length] bytes of [source] from [offset]. */
internal class FilePart(
    private val source: UploadSource,
    private val offset: Long,
    private val length: Long,
) : RequestBody() {
    override fun contentType(): MediaType = FileBytes

    override fun contentLength(): Long = length

    override fun writeTo(sink: BufferedSink) {
        reading { source.open() }.use { input ->
            reading { input.skipTo(offset) }
            val bytes = object : ForwardingSource(input.source()) {
                override fun read(sink: Buffer, byteCount: Long): Long = reading {
                    super.read(sink, byteCount).also { if (it < 0) throw EOFException("The part's end is missing") }
                }
            }
            sink.write(bytes, length)
        }
    }

    // Okio's own skip reads the bytes, which for each part of a large file is everything before it
    private fun InputStream.skipTo(offset: Long) {
        var left = offset
        while (left > 0) {
            val skipped = skip(left)
            if (skipped <= 0) throw EOFException("$left bytes before the part are missing")
            left -= skipped
        }
    }

    private inline fun <T> reading(read: () -> T): T = try {
        read()
    } catch (e: IOException) {
        throw UnreadableUploadException(e)
    }
}

/** What is being uploaded can't be read here, which says nothing about the server. */
internal class UnreadableUploadException(cause: IOException) : IOException("Can't read what is uploaded", cause)

internal val FileBytes: MediaType = "application/octet-stream".toMediaType()
