package app.katari.video.engine.mpv.proxy

import java.io.Closeable
import java.io.InputStream

/**
 * The downloaded files the proxy serves, named by the URIs the downloader stored: on Android documents of a storage
 * tree (`content://`) or plain paths (`file://`). Reading one that is gone or unreadable throws an [java.io.IOException],
 * a [SecurityException] for one the app may no longer read, or an [IllegalArgumentException] for a URI that names no
 * file.
 */
internal interface LocalMediaFiles {
    /** The name of the file [uri] names, which tells a playlist's format. */
    fun name(uri: String): String

    /**
     * The file [name] next to [uri] in its folder, or null where there is none to name. A downloaded HLS episode is one
     * folder whose playlists name their segments, keys and variant playlists by file name.
     */
    fun sibling(uri: String, name: String): String?

    fun readText(uri: String): String

    fun openFile(uri: String): OpenedLocalFile
}

/** A downloaded file open for reading; closing it closes the streams read from it. */
internal interface OpenedLocalFile : Closeable {
    /** In bytes. */
    val size: Long

    fun streamFrom(offset: Long): InputStream
}

/** Opens the bytes [range] asks for, or the whole file. */
internal fun LocalMediaFiles.open(uri: String, range: ByteRange?): OpenedLocalMedia {
    val file = openFile(uri)
    try {
        val size = file.size
        val start = range?.first?.coerceAtMost(size) ?: 0L
        val end = range?.last?.coerceAtMost(size - 1) ?: (size - 1)
        val length = (end - start + 1).coerceAtLeast(0)
        return OpenedLocalMedia(
            stream = BoundedInputStream(file.streamFrom(start), length, file),
            length = length,
            contentRange = range?.let { "bytes $start-$end/$size" },
        )
    } catch (e: Throwable) {
        file.close()
        throw e
    }
}

internal class OpenedLocalMedia(
    val stream: InputStream,
    val length: Long,
    /** Set for a range request, which is answered with 206. */
    val contentRange: String?,
) : Closeable {
    val partial: Boolean get() = contentRange != null

    override fun close() = stream.close()
}

/** Reads at most [limit] bytes of [source], then closes [file] with it. */
private class BoundedInputStream(
    private val source: InputStream,
    private var limit: Long,
    private val file: Closeable,
) : InputStream() {
    override fun read(): Int {
        if (limit <= 0) return -1
        return source.read().also { if (it >= 0) limit-- }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (limit <= 0) return -1
        val read = source.read(buffer, offset, minOf(length.toLong(), limit).toInt())
        if (read > 0) limit -= read
        return read
    }

    override fun close() {
        source.use { file.close() }
    }
}
