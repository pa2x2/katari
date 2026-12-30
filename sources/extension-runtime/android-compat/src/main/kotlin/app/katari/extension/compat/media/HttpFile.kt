package app.katari.extension.compat.media

import java.io.EOFException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.URI
import java.net.URISyntaxException

/** The bytes of a file on a web server, fetched as they are asked for, over Java's own HTTP client as on Android. */
class HttpFile(private val url: String, private val headers: Map<String, String>) {
    private var windowStart = 0L
    private var window = ByteArray(0)
    private var fetches = 0

    /** [length] bytes from [offset] on, at most [WINDOW_BYTES] of them. */
    fun read(offset: Long, length: Int): ByteArray {
        if (offset < windowStart || offset - windowStart > window.size - length) {
            window = fetch(offset)
            windowStart = offset
        }
        val start = (offset - windowStart).toInt()
        if (start + length > window.size) throw EOFException("$url ends at ${windowStart + window.size}")
        return window.copyOfRange(start, start + length)
    }

    private fun fetch(offset: Long): ByteArray {
        if (++fetches > MAX_FETCHES) throw IOException("$url has too much ahead of its description")
        val connection = connect()
        headers.forEach(connection::setRequestProperty)
        connection.setRequestProperty("Range", "bytes=$offset-${offset + WINDOW_BYTES - 1}")
        val status = connection.responseCode
        // A server that takes no ranges sends the file from its start
        val isExpected = status == HttpURLConnection.HTTP_PARTIAL ||
            (status == HttpURLConnection.HTTP_OK && offset == 0L)
        if (!isExpected) throw IOException("HTTP $status for bytes from $offset of $url")
        return connection.inputStream.use { it.readNBytes(WINDOW_BYTES) }
    }

    private fun connect(): HttpURLConnection {
        val connection = try {
            URI(url).toURL().openConnection()
        } catch (e: URISyntaxException) {
            throw MalformedURLException(e.message)
        } catch (e: IllegalArgumentException) {
            throw MalformedURLException(e.message)
        }
        if (connection !is HttpURLConnection) throw MalformedURLException("$url isn't a web address")
        connection.connectTimeout = TIMEOUT_MILLIS
        connection.readTimeout = TIMEOUT_MILLIS
        return connection
    }

    private companion object {
        const val WINDOW_BYTES = 64 * 1024

        // A healthy file takes a few; a broken one could go on without an end and keep its extension waiting
        const val MAX_FETCHES = 32
        const val TIMEOUT_MILLIS = 30_000
    }
}
