package app.katari.sync.client.server

import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okio.BufferedSink
import okio.buffer
import okio.source
import java.io.File
import java.io.FileInputStream

/** The [length] bytes of [file] from [offset]. */
internal class FilePart(private val file: File, private val offset: Long, private val length: Long) : RequestBody() {
    override fun contentType(): MediaType = FileBytes

    override fun contentLength(): Long = length

    override fun writeTo(sink: BufferedSink) {
        FileInputStream(file).use { input ->
            input.channel.position(offset)
            sink.write(input.source().buffer(), length)
        }
    }
}

internal val FileBytes: MediaType = "application/octet-stream".toMediaType()
