package eu.kanade.tachiyomi.source.aniyomi.playback

import app.katari.core.common.network.InProcessHostException
import eu.kanade.tachiyomi.animesource.model.MPVStreamable
import eu.kanade.tachiyomi.source.failure.runExtensionCode
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.Source
import okio.Timeout
import okio.buffer
import java.io.IOException
import java.nio.ByteBuffer

/**
 * This stream as a server's response to [request]; its body closes the stream. A playlist is answered whole, with its
 * text as [rewritePlaylist] makes it. The first bytes are read before answering, so that a stream that can't be read
 * fails the request rather than its body.
 */
internal fun MPVStreamable.answer(request: Request, rewritePlaylist: (String) -> String): Response = try {
    val range = request.range
    // Extensions ask for the bytes from here on once the size or the first bytes are read
    val sought = range != null && range.first > 0 && streaming { seek(range.first) } >= 0
    val size = streaming { size() }.takeIf { it >= 0 }
    when {
        range == null || size == null -> {
            if (sought) check(streaming { seek(0) } == 0L) { "The stream can't return to its start" }
            answerFrom(request, 0, size, range = null, rewritePlaylist)
        }
        range.first >= size -> {
            close()
            rangeNotSatisfiable(request, size)
        }
        range.first > 0 && !sought -> answerFrom(request, 0, size, range = null, rewritePlaylist)
        else -> answerFrom(request, range.first, size, range.first..minOf(range.last, size - 1), rewritePlaylist)
    }
} catch (e: Exception) {
    close()
    throw e as? IOException ?: InProcessHostException(e)
}

/** The bytes from [start], where the stream is, answered as [range] of its [size], or as all of it without a range. */
private fun MPVStreamable.answerFrom(
    request: Request,
    start: Long,
    size: Long?,
    range: LongRange?,
    rewritePlaylist: (String) -> String,
): Response {
    val length = range?.let { it.last - it.first + 1 } ?: size
    if (request.method == "HEAD") {
        close()
        return bytesResponse(request, size, range, Buffer().asResponseBody(null, length ?: -1))
    }
    val content = StreamSource(this).buffer()
    val _ = content.request(PLAYLIST_SNIFF_BYTES)
    val playlistType = if (start == 0L) content.playlistType() else null
    if (playlistType != null) {
        val playlist = rewritePlaylist(content.readUtf8())
        content.close()
        return response(request, 200, "OK").body(playlist.toResponseBody(playlistType)).build()
    }
    val body = if (length == null) content else WholeSource(content, length).buffer()
    return bytesResponse(request, size, range, body.asResponseBody(null, length ?: -1))
}

private fun bytesResponse(request: Request, size: Long?, range: LongRange?, body: ResponseBody): Response =
    if (range == null) {
        response(request, 200, "OK").body(body).build()
    } else {
        response(request, 206, "Partial Content")
            .header("Content-Range", "bytes ${range.first}-${range.last}/$size")
            .body(body)
            .build()
    }

internal fun rangeNotSatisfiable(request: Request, size: Long): Response =
    response(request, 416, "Range Not Satisfiable").header("Content-Range", "bytes */$size").build()

private fun response(request: Request, code: Int, message: String): Response.Builder =
    Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message(message)

/** The bytes the request asks for, up to [Long.MAX_VALUE] when it asks for all from the first on. */
internal val Request.range: LongRange?
    get() {
        val (first, last) = header("Range")?.let(RANGE::matchEntire)?.destructured ?: return null
        return ((first.toLongOrNull() ?: return null)..(last.toLongOrNull() ?: Long.MAX_VALUE)).takeUnless {
            it.isEmpty()
        }
    }

private fun BufferedSource.playlistType(): MediaType? {
    val start = peek().run {
        val _ = request(PLAYLIST_SNIFF_BYTES)
        readUtf8(minOf(buffer.size, PLAYLIST_SNIFF_BYTES))
    }
    return when {
        start.startsWith("#EXTM3U") || start.startsWith("\uFEFF#EXTM3U") -> HLS
        "<MPD" in start -> DASH
        else -> null
    }
}

/**
 * Runs [block], which calls into an extension's stream. What it throws without naming a network failure, as extensions
 * do for a host's refusal, becomes an [InProcessHostException].
 */
internal inline fun <T> streaming(block: () -> T): T = try {
    runExtensionCode(block)
} catch (e: Exception) {
    throw if (e is IOException && e.javaClass != IOException::class.java) e else InProcessHostException(e)
}

private class StreamSource(private val stream: MPVStreamable) : Source {
    // Direct, as the buffers mpv gives a stream in Aniyomi are
    private val chunk = ByteBuffer.allocateDirect(CHUNK_BYTES)

    override fun read(sink: Buffer, byteCount: Long): Long {
        if (byteCount == 0L) return 0
        chunk.clear().limit(minOf(byteCount, CHUNK_BYTES.toLong()).toInt())
        val read = streaming { stream.read(chunk) }
        if (read < 0) throw InProcessHostException("The stream couldn't be read")
        if (read == 0) return -1
        // The extension needn't have moved the buffer's position
        chunk.clear().limit(read)
        return sink.write(chunk).toLong()
    }

    override fun timeout(): Timeout = Timeout.NONE

    override fun close() = streaming { stream.close() }
}

/** The first [remaining] bytes of [source], failing when it ends before them, as a body cut short does. */
private class WholeSource(source: Source, private var remaining: Long) : ForwardingSource(source) {
    override fun read(sink: Buffer, byteCount: Long): Long {
        if (remaining == 0L) return -1
        val read = super.read(sink, minOf(byteCount, remaining))
        if (read < 0) throw InProcessHostException("The stream ended $remaining bytes early")
        remaining -= read
        return read
    }
}

private val RANGE = Regex("""bytes=(\d+)-(\d*)""")
private val HLS = "application/vnd.apple.mpegurl".toMediaType()
private val DASH = "application/dash+xml".toMediaType()

private const val PLAYLIST_SNIFF_BYTES = 1024L
private const val CHUNK_BYTES = 64 * 1024
