package app.katari.sync.client.server

import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okio.BufferedSink
import okio.buffer
import okio.source
import java.io.EOFException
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
        source.open().use { input ->
            input.skipTo(offset)
            sink.write(input.source().buffer(), length)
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
}

internal val FileBytes: MediaType = "application/octet-stream".toMediaType()
